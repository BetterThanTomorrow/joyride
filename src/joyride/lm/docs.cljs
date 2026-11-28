(ns joyride.lm.docs
  "Documentation tools for language models"
  (:require
   ["vscode" :as vscode]
   ["path" :as path]
   [joyride.lm.core :as core]
   [clojure.string :as string]))

(def agent-guide-path
  "assets/llm-contexts/agent-joyride-eval.md")

(def user-assistance-guide-path
  "assets/llm-contexts/user-assistance.md")

(def ^:private github-base-url
  "https://raw.githubusercontent.com/BetterThanTomorrow/joyride/refs/heads/master")

(defn- ^:async read-local-guide+ [extension-context file-path]
  (try
    {:type "success"
     :content (await (core/read-extension-file+ extension-context (apply path/join (string/split file-path "/"))))
     :source "local"}
    (catch :default error
      (js/console.error "Failed to read local agent guide" (.-message error))
      {:type "error"
       :message "Failed to fetch agent guide from both GitHub and local extension"})))

(defn- ^:async fetch-agent-guide+ [extension-context file-path]
  (let [timeout-ms 10000
        controller (js/AbortController.)
        signal (.-signal controller)
        timeout-id (js/setTimeout #(.abort controller) timeout-ms)]
    (try
      (let [response (await (js/fetch (str github-base-url "/" file-path) #js {:signal signal}))
            _ (js/clearTimeout timeout-id)
            _ (when-not (.-ok response)
                (throw (js/Error. (str "GitHub fetch failed: " (.-status response)))))
            text (await (.text response))]
        {:type "success"
         :content text
         :source "github"})
      (catch :default error
        (js/console.warn "Failed to fetch agent guide from GitHub" (.-message error))
        (await (read-local-guide+ extension-context file-path)))
      (finally
        (js/clearTimeout timeout-id)))))

(defn- invoke-tool! [extension-context file-path]
  (^:async fn [^js _options _token]
    (let [result (await (fetch-agent-guide+ extension-context file-path))]
      (if (= (:type result) "success")
        (core/create-success-result (:content result))
        (core/create-error-result (:message result))))))

(defn register-tool!
  "Register `tool-name` with VS Code's Language Model API, serving `file-path`.
   Returns the disposable for proper lifecycle management."
  [extension-context tool-name file-path]
  (try
    (let [tool-impl #js {:invoke (invoke-tool! extension-context file-path)
                         :extensionContext extension-context
                         :filePath file-path}
          disposable (vscode/lm.registerTool tool-name tool-impl)]
      (js/console.log tool-name "LM Tool registered successfully")
      disposable)
    (catch js/Error e
      (js/console.error "Failed to register" tool-name "LM Tool:" (.-message e))
      nil)))

(defn- ^:async sync-guide+
  "Fetches the guide at `file-path` and writes it to `target-path` when the fetch succeeds."
  [extension-context file-path target-path]
  (let [result (await (fetch-agent-guide+ extension-context file-path))]
    (if (= (:type result) "success")
      (let [target-uri (vscode/Uri.file target-path)]
        (await (vscode/workspace.fs.writeFile target-uri (.encode (js/TextEncoder.) (:content result))))
        (js/console.log "Background guide sync SUCCESS:" file-path "from" (:source result)))
      (js/console.warn "Background guide sync FAILED:" file-path (:message result)))))

(defn sync-guide-background!
  "Non-blocking sync of guide from GitHub. Writes to target-path if successful.
   Returns `nil` without waiting."
  [extension-context file-path target-path]
  (-> (sync-guide+ extension-context file-path target-path)
      (.catch (fn [error]
                (js/console.error "Background guide sync ERROR:" file-path (.-message error)))))
  nil)

(defn sync-all-guides-background!
  "Sync all guides in background after activation completes.
   Skips sync in development mode to avoid overwriting local edits."
  [^js extension-context]
  (let [extension-mode (.-extensionMode extension-context)
        development-mode? (= extension-mode 2)]
    (if development-mode?
      (js/console.log "Development mode detected - skipping background guide sync")
      (let [guides [{:file-path agent-guide-path
                     :target (path/join (.-extensionPath extension-context) agent-guide-path)}
                    {:file-path user-assistance-guide-path
                     :target (path/join (.-extensionPath extension-context) user-assistance-guide-path)}]]
        (doseq [{:keys [file-path target]} guides]
          (sync-guide-background! extension-context file-path target))))))
