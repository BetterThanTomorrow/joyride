(ns joyride.getting-started
  (:require
   ["vscode" :as vscode]
   [joyride.config :as conf]
   [joyride.content-utils :as content-utils]
   [joyride.vscode-utils :as vscode-utils]))

(defn ^:async create-and-open-content-file+ [source destination]
  (let [uri (await (content-utils/create-content-file+ source destination))
        document (await (vscode/workspace.openTextDocument uri))]
    (await (vscode/window.showTextDocument document
                                           #js {:preview false, :preserveFocus false}))))

(defn ^:async maybe-create-and-open-content+ [source destination]
  (let [exists? (await (vscode-utils/path-or-uri-exists?+ destination))]
    (when-not exists?
      (await (create-and-open-content-file+ source destination)))))

(defn ^:async maybe-create-workspace-activate-script+ []
  (await (content-utils/maybe-create-workspace-config+))
  (await (content-utils/maybe-create-workspace-copilot-instructions+))
  (await (maybe-create-and-open-content+
          (content-utils/default-content-uri ["workspace" "scripts" "workspace_activate.cljs"])
          (vscode-utils/path->uri (conf/workspace-abs-scripts-path) ["workspace_activate.cljs"]))))

(defn ^:async maybe-create-workspace-hello-script+ []
  (await (content-utils/maybe-create-workspace-config+))
  (await (content-utils/maybe-create-workspace-copilot-instructions+))
  (await (maybe-create-and-open-content+
          (content-utils/default-content-uri ["workspace" "scripts" "hello_joyride_workspace_script.cljs"])
          (vscode-utils/path->uri (conf/workspace-abs-scripts-path) ["hello_joyride_workspace_script.cljs"]))))

(defn ^:async maybe-create-user-activate-script+
  []
  (await (content-utils/maybe-create-user-config+))
  (await (maybe-create-and-open-content+
          (content-utils/default-content-uri ["user" "src" "joy_button.cljs"])
          (vscode-utils/path->uri (conf/user-abs-src-path) ["joy_button.cljs"])))
  (await (maybe-create-and-open-content+
          (content-utils/default-content-uri ["user" "scripts" "user_activate.cljs"])
          (vscode-utils/path->uri (conf/user-abs-scripts-path) ["user_activate.cljs"]))))

(defn ^:async maybe-create-user-hello-script+
  []
  (await (content-utils/maybe-create-user-config+))
  (await (content-utils/maybe-create-content+ (content-utils/default-content-uri ["user" "scripts" "hello_joyride_user_script.js"])
                                              (vscode-utils/path->uri (conf/user-abs-scripts-path) ["hello_joyride_user_script.js"])))
  (await (maybe-create-and-open-content+
          (content-utils/default-content-uri ["user" "scripts" "hello_joyride_user_script.cljs"])
          (vscode-utils/path->uri (conf/user-abs-scripts-path) ["hello_joyride_user_script.cljs"]))))