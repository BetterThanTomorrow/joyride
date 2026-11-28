(ns joyride.extension
  (:require
   ["vscode" :as vscode]
   [joyride.content-utils :as content-utils]
   [joyride.db :as db]
   [joyride.flare.sidebar :as flare-sidebar]
   [joyride.getting-started :as getting-started]
   [joyride.lifecycle :as life-cycle]
   [joyride.lm :as lm]
   [joyride.lm.docs :as lm-docs]
   [joyride.mcp.server :as mcp-server]
   [joyride.nrepl :as nrepl]
   [joyride.output :as output]
   [joyride.sci :as jsci]
   [joyride.scripts-handler :as scripts-handler]
   [joyride.utils :refer [jsify]]
   [joyride.vscode-utils :as utils :refer [info]]
   [joyride.when-contexts :as when-contexts]
   [joyride.who-tracking :as who-tracking]
   [promesa.core :as p]))

(defn- register-command! [^js context command-id var]
  (let [disposable (vscode/commands.registerCommand command-id var)]
    (swap! db/!app-db update :disposables conj disposable)
    (.push (.-subscriptions context) disposable)))

(defn- clear-disposables!+ []
  (-> (p/run! (fn [^js disposable]
                (.dispose disposable))
              (:disposables @db/!app-db))
      (.then (fn []
               (swap! db/!app-db assoc :disposables [])))))

(defn run-code+
  ([]
   (p/let [input (vscode/window.showInputBox #js {:title "Run Code"
                                                  :placeHolder "(inc 41)"
                                                  :prompt "Enter some code to be evaluated"
                                                  :ignoreFocusOut true})]
     (when input
       (run-code+ input))))
  ([code]
   (who-tracking/record-evaluation! "joyride-user")
   (let [{:evaluation/keys [context end!]} (output/start-evaluation! code
                                                                     {:output/who "joyride-user"
                                                                      :output/ns (str @jsci/!last-ns)})]
     (-> (js/Promise. (fn [resolve]
                        (resolve (jsci/eval-string code @jsci/!last-ns context))))
         (.finally end!)
         (.catch (fn [e]
                   (output/reveal!)
                   (throw (js/Error. e))))))))

(defn evaluate-selection+
  "Evaluates the selection by first copying it to the clipboard and reading it from there.
   Restores the original clipboard content after reading it from the clipboard.
   The reason to do it like this is that it will work regardless of where text is selected.
   Also in Markdown previews or terminal, or QuickPick prompts, or anywhere."
  []
  (p/do
    (p/delay 200)
    ; We use native JS promises for clipboard reading to avoid stack overflow issues
    ; https://github.com/BetterThanTomorrow/joyride/issues/218
    (p/let [before-clipboard (.then (vscode/env.clipboard.readText) identity)
            _ (vscode/commands.executeCommand "editor.action.clipboardCopyAction")
            selection (.then (vscode/env.clipboard.readText) identity)
            _ (vscode/env.clipboard.writeText before-clipboard)]
      (when (not= selection before-clipboard)
        (run-code+ selection)))))

(defn reveal-output-terminal
  "Reveals where Joyride's output went, without taking focus."
  []
  (output/reveal!))

(defn ^:async start-nrepl-server+ [root-path]
  (await (nrepl/start-server+ {:root-path (or root-path vscode/workspace.rootPath)})))

(def api (jsify {:startNReplServer start-nrepl-server+
                 :getContextValue when-contexts/context
                 :runCode run-code+}))

(defn- register-commands!
  "Registers Joyride's commands in `extension-context`."
  [extension-context]
  (register-command! extension-context "joyride.runCode" #'run-code+)
  (register-command! extension-context "joyride.evaluateSelection" #'evaluate-selection+)
  (register-command! extension-context "joyride.revealOutputTerminal" #'reveal-output-terminal)
  (register-command! extension-context "joyride.runWorkspaceScript" #'scripts-handler/run-workspace-script+)
  (register-command! extension-context "joyride.runUserScript" #'scripts-handler/run-user-script+)
  (register-command! extension-context "joyride.openWorkspaceScript" #'scripts-handler/open-workspace-script+)
  (register-command! extension-context "joyride.openUserScript" #'scripts-handler/open-user-script+)
  (register-command! extension-context "joyride.createUserScript" #(scripts-handler/create-and-open-user-file+ :scripts))
  (register-command! extension-context "joyride.createUserSourceFile" #(scripts-handler/create-and-open-user-file+ :src))
  (register-command! extension-context "joyride.openUserDirectory" #'scripts-handler/open-user-joyride-directory+)
  (register-command! extension-context "joyride.createUserActivateScript" #'getting-started/maybe-create-user-activate-script+)
  (register-command! extension-context "joyride.createUserHelloScript" #'getting-started/maybe-create-user-hello-script+)
  (register-command! extension-context "joyride.createWorkspaceActivateScript" #'getting-started/maybe-create-workspace-activate-script+)
  (register-command! extension-context "joyride.createWorkspaceHelloScript" #'getting-started/maybe-create-workspace-hello-script+)
  (register-command! extension-context "joyride.startNReplServer" #'start-nrepl-server+)
  (register-command! extension-context "joyride.stopNReplServer" #'nrepl/stop-server+)
  (register-command! extension-context "joyride.startMcpServer" (fn [] (mcp-server/start!+ extension-context)))
  (register-command! extension-context "joyride.stopMcpServer" (fn [] (mcp-server/stop!+ extension-context)))
  (register-command! extension-context "joyride.registerMcpServerWithCursor" (fn [] (mcp-server/register-with-cursor!+ extension-context)))
  (register-command! extension-context "joyride.disableNReplMessageLogging" #'nrepl/disable-message-logging!))

(defn ^:export activate [^js context]
  (js/console.time "activation")
  (js/console.timeLog "activation" "Joyride activate START")

  (when context
    (swap! db/!app-db assoc
           :extension-context context
           :workspace-root-path vscode/workspace.rootPath
           :joyride/starting? true)
    (output/register-lifecycle! context))

  (let [{:keys [extension-context]} @db/!app-db]
    (register-commands! extension-context)
    (-> (when-contexts/set-context!+ ::when-contexts/joyride.isActive true)
        (p/catch (fn [e]
                   (js/console.error "Joyride: Could not set the isActive when-context" e))))
    (when-contexts/initialize-flare-contexts!)
    (flare-sidebar/register-flare-provider! 1)
    (doseq [lm-disposable (lm/register-tools!)]
      (swap! db/!app-db update :disposables conj lm-disposable)
      (.push (.-subscriptions ^js extension-context) lm-disposable))
    (lm-docs/sync-all-guides-background! extension-context)
    (mcp-server/init-cursor-mcp-when-contexts!)
    (-> (mcp-server/maybe-start!+ extension-context)
        (p/catch (fn [e]
                   (js/console.error "Joyride: Error while starting the MCP server" e))))
    (when context (-> (content-utils/maybe-create-user-project+)
                      (p/catch
                       (fn [e]
                         (js/console.error "Joyride: Error while creating user project content" e)))
                      (p/then
                       (fn [_r]
                         (p/do! (life-cycle/maybe-run-init-script+ #(scripts-handler/run-user-script+ % "joyride")
                                                                   (:user (life-cycle/init-scripts)))
                                (when vscode/workspace.rootPath
                                  (life-cycle/maybe-run-init-script+ #(scripts-handler/run-workspace-script+ % "joyride")
                                                                     (:workspace (life-cycle/init-scripts))))
                                (output/append-line-other-out! "🟢 Joyride VS Code with Clojure. 🚗💨"))))
                      (p/catch
                       (fn [e]
                         (js/console.error "Joyride: Error while running the init scripts" e)))
                      (p/finally
                       (fn [& _]
                         (swap! db/!app-db assoc :joyride/starting? false)))))
    (js/console.timeLog "activation" "Joyride activate END")
    (js/console.timeEnd "activation")
    api))

(defn ^:export deactivate []
  (-> (js/Promise.allSettled [(when-contexts/set-context!+ ::when-contexts/joyride.isActive false)
                              (when (nrepl/server-running?)
                                (nrepl/stop-server+))
                              (mcp-server/stop!+ (db/extension-context) {:lifecycle/silent? true})
                              (clear-disposables!+)])
      (.then (fn [results]
               (doseq [^js result results
                       :when (and (= "rejected" (.-status result))
                                  (not (utils/canceled? (.-reason result))))]
                 (js/console.error "Joyride: Error while deactivating" (.-reason result)))))))

(defn before [done]
  (js/console.log "shadow-cljs before reloading joyride")
  (-> (clear-disposables!+)
      (p/then done)))

(defn after []
  (info "shadow-cljs reloaded Joyride")
  (js/console.log "shadow-cljs Reloaded Joyride")
  (activate nil))

(comment
  (def ba (before after)))
