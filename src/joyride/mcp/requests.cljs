(ns joyride.mcp.requests
  (:require
   ["vscode" :as vscode]
   [joyride.lm.evaluation :as evaluation]
   [vscode-mcp.manifest :as manifest]
   [vscode-mcp.requests :as mcp-requests]
   [vscode-mcp.responses :as responses]))

(defn- lm-result->mcp-result [^js result]
  (if-not result
    {:content [{:type "text" :text "nil"}]}
    (let [content-parts (.-content result)
          mcp-content (mapv (fn [^js part]
                              {:type "text"
                               :text (.-value part)})
                            content-parts)]
      {:content mcp-content})))

(defn- call-tool-impl+ [tool-name args]
  (let [options #js {:input (clj->js args)}
        token #js {:isCancellationRequested false}]
    (case tool-name
      "joyride_evaluate_code"
      (evaluation/invoke-tool+ options token)

      (throw (js/Error. (str "Unknown tool: " tool-name))))))

(defn- get-settings []
  (let [config (vscode/workspace.getConfiguration "joyride.lm")]
    {"config.joyride.lm.enableReplTool" (.get config "enableReplTool")}))

(defn- request-opts []
  {:settings (get-settings)
   :initialize-opts {:base-text "Joyride MCP server provides access to VS Code Extension API via the Small Clojure Interpreter (SCI)."
                     :settings (get-settings)}})

(defn- ^:async call-tool-response+
  "Calls the tool `tool-name` with `args`, and resolves to the response for request `id`, a failure included."
  [id tool-name args]
  (try
    (let [lm-result (await (call-tool-impl+ tool-name args))]
      (responses/success-response id (lm-result->mcp-result lm-result)))
    (catch :default e
      (responses/success-response id {:content [{:type "text" :text (.-message e)}]
                                      :isError true}))))

(defn ^:async handle-request+
  [{:keys [extension-context]} request]
  (let [{:keys [method params id]} request
        opts (request-opts)
        manifest-data (manifest/manifest-data extension-context)]
    (case method
      "tools/call"
      (let [tool-name (:name params)
            args (:arguments params)
            allowed (manifest/tool-call-allowed? manifest-data tool-name {:settings (:settings opts)})]
        (cond
          (= :disabled allowed) (responses/error-response id -32601 "Unknown tool")
          :else (await (call-tool-response+ id tool-name args))))
      (await (mcp-requests/handle-manifest-request manifest-data request opts)))))
