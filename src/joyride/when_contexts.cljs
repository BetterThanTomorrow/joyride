(ns joyride.when-contexts
  (:require ["vscode" :as vscode]
            [joyride.config :as conf]
            [joyride.vscode-utils :as vscode-utils]))

(defonce ^:private !db (atom {:contexts {::joyride.isActive false
                                         ::joyride.isMcpServerRunning false
                                         ::joyride.mcpServerRegisteredWithCursor false
                                         ::joyride.isCursorMcpAvailable false
                                         ::joyride.isNReplServerRunning false
                                         ::joyride.userActivateScriptExists false
                                         ::joyride.userHelloScriptExists false
                                         ::joyride.workspaceActivateScriptExists false
                                         ::joyride.workspaceHelloScriptExists false
                                         ::joyride.flare.sidebar-1.isActive false
                                         ::joyride.flare.sidebar-2.isActive false
                                         ::joyride.flare.sidebar-3.isActive false
                                         ::joyride.flare.sidebar-4.isActive false
                                         ::joyride.flare.sidebar-5.isActive false}}))

(defn ^:async set-context!+
  "Sets the when-context `k` to `v`, in Joyride's store at once and in VS Code when the command settles. A failure, synchronous or not, rejects."
  [k v]
  (swap! !db assoc-in [:contexts k] v)
  (await (vscode/commands.executeCommand "setContext" (name k) v)))

(defn context [k]
  (get-in @!db [:contexts (if (string? k)
                            (keyword (str "joyride.when-contexts/" k))
                            k)]))

(defn set-flare-content-context!
  "Sets the isActive context for a flare slot. Returns `nil` without waiting."
  [slot has-content?]
  (-> (case slot
        1 (set-context!+ ::joyride.flare.sidebar-1.isActive has-content?)
        2 (set-context!+ ::joyride.flare.sidebar-2.isActive has-content?)
        3 (set-context!+ ::joyride.flare.sidebar-3.isActive has-content?)
        4 (set-context!+ ::joyride.flare.sidebar-4.isActive has-content?)
        5 (set-context!+ ::joyride.flare.sidebar-5.isActive has-content?)
        (throw (ex-info "Invalid flare slot" {:slot slot})))
      (.catch (fn [e]
                (js/console.error "Joyride: Could not set the flare slot's when-context:" e))))
  nil)

(defn initialize-flare-contexts!
  "Initialize all flare content contexts, except slot 1, to false"
  []
  (set-flare-content-context! 1 true)
  (doseq [slot (range 2 6)]
    (set-flare-content-context! slot false)))

(comment
  ;; Interactive testing and development

  ;; Check current context state
  @!db

  ;; Check specific contexts
  (context ::joyride.userActivateScriptExists)
  (context "joyride.userActivateScriptExists")
  (context ::joyride.userHelloScriptExists)
  (context "joyride.userHelloScriptExists")
  (context ::joyride.workspaceActivateScriptExists)
  (context ::joyride.workspaceHelloScriptExists)

  ;; Manual context testing
  (set-context!+ ::joyride.userActivateScriptExists true)
  (set-context!+ ::joyride.userActivateScriptExists false)

  ;; Check file paths being used
  [(conf/user-abs-scripts-path)
   (conf/workspace-abs-scripts-path)]

  ;; Test path->uri helper
  (vscode-utils/path->uri (conf/user-abs-scripts-path) ["user_activate.cljs"])

  ;; Test file existence manually
  (-> (vscode-utils/path-or-uri-exists?+
       (vscode-utils/path->uri (conf/user-abs-scripts-path) ["user_activate.cljs"]))
      (.then (fn [it-exists?]
               (def it-exists? it-exists?))))

;; Reset all script contexts to false
  (do
    (set-context!+ ::joyride.userActivateScriptExists false)
    (set-context!+ ::joyride.userHelloScriptExists false)
    (set-context!+ ::joyride.workspaceActivateScriptExists false)
    (set-context!+ ::joyride.workspaceHelloScriptExists false)
    @!db)

  (context "joyride.isActive"))