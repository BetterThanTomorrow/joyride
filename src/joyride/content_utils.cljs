(ns joyride.content-utils
  (:require
   ["path" :as path]
   ["vscode" :as vscode]
   [joyride.config :as conf]
   [joyride.vscode-utils :as vscode-utils]
   [joyride.when-contexts :as when-contexts]))

(def ^:private github-base-url
  "https://raw.githubusercontent.com/BetterThanTomorrow/joyride/master")

(defn- source-uri-to-github-url
  "Convert a local source URI to a GitHub raw URL"
  [^js source-uri]
  (let [fs-path (.-fsPath source-uri)
        assets-marker "assets/getting-started-content"
        assets-index (.indexOf fs-path assets-marker)]
    (when (>= assets-index 0)
      (let [relative-path (.substring fs-path assets-index)]
        (str github-base-url "/" relative-path)))))

(def ^:private fetch-timeout-ms 10000)

(defn- ^:async fetch-content-from-github+
  "Fetch content from GitHub with timeout and error handling"
  [github-url]
  (let [controller (js/AbortController.)
        signal (.-signal controller)
        timeout-id (js/setTimeout #(.abort controller) fetch-timeout-ms)]
    (try
      (let [response (await (js/fetch github-url #js {:signal signal}))
            _ (when-not (.-ok response)
                (throw (js/Error. (str "GitHub fetch failed: " (.-status response)))))
            arrayBuffer (await (.arrayBuffer response))
            uint8Array (js/Uint8Array. arrayBuffer)]
        {:type "success"
         :content uint8Array
         :source "github"})
      (catch :default error
        (js/console.warn "Failed to fetch content from GitHub" (.-message error))
        {:type "error"
         :message (str "Failed to fetch from GitHub: " (.-message error))})
      (finally
        (js/clearTimeout timeout-id)))))

(defn ^:async update-script-contexts!+
  "Updates VS Code context variables based on current script file existence"
  []
  (let [user-activate-exists? (await (vscode-utils/path-or-uri-exists?+
                                      (vscode-utils/path->uri (conf/user-abs-scripts-path) ["user_activate.cljs"])))
        user-hello-exists? (await (vscode-utils/path-or-uri-exists?+
                                   (vscode-utils/path->uri (conf/user-abs-scripts-path) ["hello_joyride_user_script.cljs"])))
        ws-scripts-path (conf/workspace-abs-scripts-path)
        ws-activate-exists? (when ws-scripts-path
                              (await (vscode-utils/path-or-uri-exists?+
                                      (vscode-utils/path->uri ws-scripts-path ["workspace_activate.cljs"]))))
        ws-hello-exists? (when ws-scripts-path
                           (await (vscode-utils/path-or-uri-exists?+
                                   (vscode-utils/path->uri ws-scripts-path ["hello_joyride_workspace_script.cljs"]))))]
    (await (when-contexts/set-context!+ ::when-contexts/joyride.userActivateScriptExists user-activate-exists?))
    (await (when-contexts/set-context!+ ::when-contexts/joyride.userHelloScriptExists user-hello-exists?))
    (await (when-contexts/set-context!+ ::when-contexts/joyride.workspaceActivateScriptExists ws-activate-exists?))
    (await (when-contexts/set-context!+ ::when-contexts/joyride.workspaceHelloScriptExists ws-hello-exists?))))

(defn default-content-uri [sub-path]
  (vscode-utils/path->uri (vscode-utils/extension-path) (concat ["assets" "getting-started-content"] sub-path)))

(defn ^:async create-content-file+ [source-uri ^js destination-uri]
  (js/console.info "Creating " ^String (.-fsPath destination-uri))
  (let [github-url (source-uri-to-github-url source-uri)
        github-result (when github-url
                        (await (fetch-content-from-github+ github-url)))
        _ (await (vscode/workspace.fs.createDirectory (->> destination-uri
                                                           .-fsPath
                                                           path/dirname
                                                           vscode/Uri.file)))]
    (if (and github-result (= (:type github-result) "success"))
      ;; GitHub fetch succeeded, write the content
      (await (vscode/workspace.fs.writeFile destination-uri (:content github-result)))
      ;; Fallback to current behavior (copy from local assets)
      (await (vscode/workspace.fs.copy source-uri destination-uri)))
    (await (update-script-contexts!+))
    destination-uri))

(defn ^:async maybe-create-content+
  "Copies `source-uri` to `destination-uri` if the latter does not exist.
   Returns nil if `destination-uri` already exists."
  [source-uri destination-uri]
  (let [exists? (await (vscode-utils/path-or-uri-exists?+ destination-uri))]
    (when-not exists?
      (await (create-content-file+ source-uri destination-uri)))))

(defn maybe-create-user-readme+ []
  (maybe-create-content+ (default-content-uri ["user" "README.md"])
                         (vscode-utils/path->uri (conf/user-abs-joyride-path) ["README.md"])))

(defn maybe-create-workspace-config+ []
  (maybe-create-content+ (default-content-uri ["workspace" "deps.edn"])
                         (vscode-utils/path->uri (conf/workspace-abs-joyride-path) ["deps.edn"])))

(defn maybe-create-user-config+ []
  (maybe-create-content+ (default-content-uri ["user" "deps.edn"])
                         (vscode-utils/path->uri (conf/user-abs-joyride-path) ["deps.edn"])))

(defn maybe-create-user-gitignore+ []
  (maybe-create-content+ (default-content-uri ["user" ".gitignore"])
                         (vscode-utils/path->uri (conf/user-abs-joyride-path) [".gitignore"])))

(defn maybe-create-user-workspace-activate+ []
  (maybe-create-content+ (default-content-uri ["user" ".joyride" "scripts" "workspace_activate.cljs"])
                         (vscode-utils/path->uri (conf/user-abs-joyride-path) [".joyride" "scripts" "workspace_activate.cljs"])))

(defn maybe-create-user-copilot-instructions+ []
  (maybe-create-content+ (default-content-uri ["user" ".github" "copilot-instructions.md"])
                         (vscode-utils/path->uri (conf/user-abs-joyride-path) [".github" "copilot-instructions.md"])))

(defn maybe-create-workspace-copilot-instructions+ []
  (maybe-create-content+ (default-content-uri ["workspace" ".github" "copilot-instructions.md"])
                         (vscode-utils/path->uri (conf/workspace-abs-joyride-path) [".github" "copilot-instructions.md"])))

(defn maybe-create-user-llm-contexts-marker+ []
  (maybe-create-content+ (default-content-uri ["user" ".github" "llm-contexts-0.0.73.txt"])
                         (vscode-utils/path->uri (conf/user-abs-joyride-path) [".github" "llm-contexts-0.0.73.txt"])))

(defn ^:async maybe-create-user-project+ []
  (await (vscode/workspace.fs.createDirectory (vscode-utils/path->uri (conf/user-abs-joyride-path) ["scripts"])))
  (await (vscode/workspace.fs.createDirectory (vscode-utils/path->uri (conf/user-abs-joyride-path) ["src"])))
  (await (maybe-create-user-readme+))
  (await (maybe-create-user-config+))
  (await (maybe-create-user-gitignore+))
  (await (maybe-create-user-workspace-activate+))
  (let [created? (await (maybe-create-user-copilot-instructions+))]
    (when created?
      (await (maybe-create-user-llm-contexts-marker+)))))

