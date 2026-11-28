(ns fixtures.missing-await
  "Lines ending in `; R` get a `:joyride/missing-await` finding."
  {:clj-kondo/config '{:linters {:misplaced-async-metadata {:level :off}
                                 :joyride/missing-await {:level :warning}}}}
  (:require ["fs" :as fs]
            ["vscode" :as vscode]
            [promesa.core :as p]
            [sci.core :as sci]))

(defn read+ [x] (js/Promise.resolve x))

(defn handle [_] nil)

;; Reported

(defn ^:async let-binding+ [x]
  (let [y (read+ x)] ; R
    (await y)))

(defn ^:async statement+ [x]
  (read+ x) ; R
  :done)

(defn ^:async returned+ [x]
  (read+ x)) ; R

(defn ^:async argument-of-awaited+ [x]
  (await (read+ (read+ x)))) ; R

(defn ^:async argument+ [x]
  (str (read+ x))) ; R

(defn ^:async in-try+ [x]
  (try
    (read+ x) ; R
    (catch :default _ nil)))

(defn ^:async combinator-not-awaited+ [a b]
  (let [both (js/Promise.all [(read+ a) (read+ b)])] ; R
    (await both)))

(defn ^:async threaded+ [x]
  (-> x (read+)) ; R
  :done)

(defn ^:async promesa-not-awaited+ [x]
  (p/let [y (read+ x)] y) ; R
  :done)

(defn anonymous-async-fns []
  [(^:async fn []
     (read+ 1)) ; R
   (fn ^:async named []
     (read+ 2))]) ; R

(defn ^{:async true} map-meta+ [x]
  (read+ x)) ; R

(defn ^:async fs-binding+ [uri]
  (let [stat (vscode/workspace.fs.stat uri)] ; R
    (await stat)))

(defn ^:async fs-returned+ [uri]
  (vscode/workspace.fs.readFile uri)) ; R

(defn ^:async node-fs-returned+ [path]
  (fs/promises.rm path #js {:force true})) ; R

(defn ^:async node-fs-awaited+ [path]
  (await (fs/promises.rm path #js {:force true})))

(defn ^:async commands+ []
  (vscode/commands.executeCommand "x") ; R
  (.executeCommand vscode/commands "x") ; R
  :done)

(defn ^:async configuration+ [cfg]
  (.update cfg "k" 1) ; R
  :done)

(defn ^:async fetch-not-awaited+ [url]
  (let [response (js/fetch url)] ; R
    (await response)))

(defn ^:async response-body+ [response]
  (.text response) ; R
  (.json response) ; R
  (.arrayBuffer response) ; R
  :done)

(defn ^:async crawled+ [crawler]
  (-> crawler (.crawl "/") (.withPromise)) ; R
  :done)

;; A promise used as a test in an ^:async fn is reported as a missing await, not also as a promise used as a test
(defn ^:async tested+ [x]
  (when (read+ x) ; R
    :yes))

(defn ^:async notification+ []
  (vscode/window.showInformationMessage "hi") ; R
  :done)

;; Not reported

(defn ^:async awaited+ [x]
  (let [y (await (read+ x))]
    (await (read+ y))))

(defn ^:async combinator+ [a uri]
  (await (js/Promise.all [(read+ a) (vscode/workspace.fs.stat uri)])))

(defn ^:async started-with-catch+ [x]
  (.catch (read+ x) handle)
  (.catch (vscode/window.showInformationMessage "hi") handle)
  (-> (read+ x) (.catch handle))
  :done)

(defn ^:async threaded-awaited+ [x]
  (await (-> x read+)))

(defn ^:async not-thenables+ [cfg]
  (.get cfg "k"))

(defn ^:async in-plain-fns+ [xs]
  (let [ps (.map xs (fn [x] (read+ x)))
        qs (mapv #(read+ %) xs)]
    (await (js/Promise.all (concat ps qs)))))

(defn ^:async awaited-tails+ [x]
  [(await (if x (str x) (read+ x)))
   (await (when x (read+ 1)))
   (await (let [a 1] (read+ a)))
   (await (try (read+ 1) (catch :default _ nil)))
   (await (cond x (read+ 1) :else (read+ 2)))
   (await (case x :a (read+ 1) nil))
   (await (or x (read+ 1)))
   (await (and x (read+ 1)))
   (await (do (println x) (read+ 1)))
   (await (.text (await (js/fetch x))))])

(defn ^:async not-a-promise-fn+ [ctx s]
  (:val (sci/eval-string+ ctx s)))

(defn ^:async in-letfn+ []
  (letfn [(g [] (read+ 1))]
    (await (g))))

(defn ^:async in-promesa+ [x]
  (await (p/let [y (read+ x)] y)))

(defn ^:async in-comment+ [x]
  (comment (read+ x))
  (await (read+ x)))

(defn ^:async quoted+ []
  '(read+ 1))

(defn plain+ [x]
  (read+ x))

(defn misplaced-async-meta []
  [(fn ^:async [] (read+ 1))
   ^:async (fn [] (read+ 2))])
