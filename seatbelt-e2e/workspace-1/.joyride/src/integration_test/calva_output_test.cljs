(ns integration-test.calva-output-test
  "Joyride's output to Calva's Output Destinations, through the Calva stub in `seatbelt-e2e/calva-stub`,
   which the test run loads as Calva."
  (:require [cljs.test :refer [is testing]]
            [clojure.string :as string]
            [integration-test.macros :refer [deftest-async]]
            [promesa.core :as p]
            ["vscode" :as vscode]))

(defn- calva-stub+
  "Activates the Calva stub, and resolves to the API it gives tests."
  []
  (p/let [^js extension (vscode/extensions.getExtension "betterthantomorrow.calva")
          ^js exports (.activate extension)]
    (.-stub exports)))

(defn- logged
  "Returns the calls the Calva stub's `log()` got that show a message, as `[category text]` pairs,
   with the evaluation id last when there is one: the id Joyride sent with the message, or the id
   the stub gave the code of an evaluation."
  [^js stub]
  (->> (.calls stub)
       (filter #(.. ^js % -options -display))
       (mapv (fn [^js call]
               (let [^js message (.-message call)
                     evaluation-id (or (.-evaluationId message)
                                       (.. call -result -evaluationId))]
                 (cond-> [(.-category message) (.-text message)]
                   evaluation-id (conj evaluation-id)))))))

(defn- joyride-output-pty
  "Returns the pseudoterminal behind the Joyride Output terminal, or `nil` without the terminal."
  []
  (some-> (some #(when (= "Joyride Output" (.-name %)) %) vscode/window.terminals)
          .-creationOptions
          .-pty))

(defn- run-code-watching+
  "Runs `code` with Run Code, with the Calva stub printing to `printed-to` and skipping `skipped`, and
   resolves to its result and what Joyride Output got meanwhile. First runs `nil` with the stub's
   default destinations, which creates Joyride Output when it is missing."
  [^js stub printed-to skipped code]
  (p/let [_ (.resetDestinations stub)
          _ (vscode/commands.executeCommand "joyride.runCode" "nil")
          _ (.setDestinations stub (clj->js printed-to) (clj->js skipped))
          _ (.clear stub)
          !written (atom "")
          ^js subscription (.onDidWrite (joyride-output-pty) #(swap! !written str %))
          result (vscode/commands.executeCommand "joyride.runCode" code)
          _ (p/delay 100)
          _ (.dispose subscription)]
    {:result result
     :written (string/replace @!written #"\u001b\[[0-9;]*m" "")}))

(deftest-async evaluation-goes-to-calva
  {:after (p/let [^js stub (calva-stub+)]
            (.resetDestinations stub))}
  (testing "With Calva printing to a destination, Run Code goes to Calva, and not to Joyride Output"
    (p/let [^js stub (calva-stub+)
            {:keys [result written]} (run-code-watching+ stub ["output-sidebar"] [] "(+ 40 2)")
            [[_ _ code-id] :as messages] (drop-while #(not= ["evaluatedCode" "(+ 40 2)"] (take 2 %))
                                                     (logged stub))]
      (is (= 42 result)
          "Run Code resolves to the value")
      (is (= [["evaluatedCode" "(+ 40 2)" code-id]
              ["evaluationResults" "42" code-id]]
             messages)
          "Calva gets the code and its result, the result with the evaluation id Calva gave the code")
      (is (number? code-id)
          "Calva gave the code an evaluation id")
      (is (not (string/includes? written "(+ 40 2)"))
          "Joyride Output doesn't show what Calva printed"))))

(deftest-async evaluation-goes-to-joyride-output-when-calva-skips-it
  (testing "With Calva printing nowhere, only skipping the REPL Window, Run Code goes to Calva and Joyride Output"
    (p/let [^js stub (calva-stub+)
            {:keys [result written]} (run-code-watching+ stub [] ["repl-window"] "(+ 41 2)")]
      (is (= 43 result)
          "Run Code resolves to the value")
      (is (some #(= ["evaluatedCode" "(+ 41 2)"] (take 2 %)) (logged stub))
          "Calva gets the code")
      (is (string/includes? written "(+ 41 2)")
          "Joyride Output shows the code"))))
