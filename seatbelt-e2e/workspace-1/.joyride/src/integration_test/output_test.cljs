(ns integration-test.output-test
  (:require [cljs.test :refer [is testing]]
            [clojure.string :as string]
            [integration-test.macros :refer [deftest-async]]
            [promesa.core :as p]
            ["vscode" :as vscode]))

(deftest-async eval-produces-output-without-error
  (testing "Evaluating code via Joyride command succeeds (exercises who/info-line path)"
    (p/let [result (vscode/commands.executeCommand "joyride.runCode" "(+ 1 2)")]
      (is (= 3 result)
          "Eval via runCode command works with updated output pipeline"))))

(deftest-async sequential-evals-succeed
  (testing "Multiple sequential evals succeed (exercises who-tracking recording)"
    (p/let [r1 (vscode/commands.executeCommand "joyride.runCode" "(+ 1 1)")
            r2 (vscode/commands.executeCommand "joyride.runCode" "(+ 2 2)")
            r3 (vscode/commands.executeCommand "joyride.runCode" "(+ 3 3)")]
      (is (= 2 r1) "First eval returns correct result")
      (is (= 4 r2) "Second eval returns correct result")
      (is (= 6 r3) "Third eval returns correct result"))))

(deftest-async eval-with-side-effects
  (testing "Eval with println succeeds (exercises output capture path)"
    (p/let [result (vscode/commands.executeCommand "joyride.runCode"
                                                   "(do (println \"hello\") 42)")]
      (is (= 42 result)
          "Eval with println returns final value"))))

(deftest-async eval-preserves-namespace-state
  (testing "Namespace state persists across evals (who-tracking doesn't interfere)"
    (p/let [_ (vscode/commands.executeCommand "joyride.runCode" "(def test-output-var 99)")
            result (vscode/commands.executeCommand "joyride.runCode" "test-output-var")]
      (is (= 99 result)
          "Var defined in first eval is accessible in second eval"))))

(defn- joyride-output-pty
  "Returns the pseudoterminal behind the Joyride Output terminal."
  []
  (some-> (some #(when (= "Joyride Output" (.-name %)) %) vscode/window.terminals)
          .-creationOptions
          .-pty))

(deftest-async promesa-let-echoed-once
  (testing "Joyride Output shows the value a script's own p/let settles to, once"
    (p/let [_ (vscode/commands.executeCommand "joyride.runCode" "nil")
            !written (atom "")
            subscription (.onDidWrite (joyride-output-pty) #(swap! !written str %))
            result (vscode/commands.executeCommand "joyride.runCode"
                                                   "(do (require '[promesa.core :as p]) (p/let [x 4710] (inc x)))")
            _ (p/delay 100)
            _ (.dispose subscription)
            written (string/replace @!written #"\u001b\[[0-9;]*m" "")]
      (is (= 4711 result)
          "Run Code resolves to the value")
      (is (= ["#<Promise 4711>"] (re-seq #"#<Promise[^>]*>" written))
          "Joyride Output shows the settled value once, and no pending promise"))))
