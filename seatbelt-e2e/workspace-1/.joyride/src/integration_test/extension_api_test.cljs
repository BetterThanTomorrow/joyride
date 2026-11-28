(ns integration-test.extension-api-test
  (:require [cljs.test :refer [testing is]]
            [integration-test.macros :refer [deftest-async]]
            [promesa.core :as p]
            ["vscode" :as vscode]))

(defn- joyride-api []
  (.-exports (vscode/extensions.getExtension "betterthantomorrow.joyride")))

(deftest-async start-nrepl-server-returns-native-promise
  (testing "The extension API's startNReplServer returns a native promise"
    (let [api (joyride-api)
          running-before? (.getContextValue api "joyride.isNReplServerRunning")
          result (.startNReplServer api)]
      (is (instance? js/Promise result)
          "startNReplServer returns a native promise")
      (if running-before?
        (p/catch result (fn [_] :already-running))
        (p/do result
              (vscode/commands.executeCommand "joyride.stopNReplServer"))))))
