(ns fixtures.await-in-binding
  "Lines ending in `; R` get a `:joyride/await-in-binding` finding."
  {:clj-kondo/config '{:linters {:joyride/await-in-binding {:level :warning}}}}
  (:require [sci.core :as sci]))

(def ^:dynamic *x* nil)

(defn read+ [x] (js/Promise.resolve x))

(defn evaluate [x] x)

;; Reported

(defn ^:async in-binding+ [x]
  (binding [*x* x]
    (await (read+ x)))) ; R

(defn ^:async in-sci-binding+ [v x]
  (sci/binding [v x]
    (await (read+ x)))) ; R

(defn ^:async in-sci-with-bindings+ [v x]
  (sci/with-bindings {v x}
    (evaluate x)
    (inc (await (read+ x))))) ; R

(defn ^:async nested-in-binding+ [x]
  (binding [*x* x]
    (let [y (evaluate x)]
      (when y
        (await (read+ y)))))) ; R

;; Not reported

(defn ^:async await-after-binding+ [x]
  (let [result (binding [*x* x]
                 (evaluate x))]
    (await result)))

(defn ^:async await-around-binding+ [v x]
  (await (sci/binding [v x]
           (evaluate x))))

(defn ^:async await-in-binding-vector+ [x]
  (binding [*x* (await (read+ x))]
    (evaluate x)))

(defn ^:async async-fn-in-binding+ [x]
  (binding [*x* x]
    (^:async fn []
      (await (read+ x)))))
