(ns fixtures.promise-as-test
  "Lines ending in `; R` get a `:joyride/promise-as-test` finding."
  {:clj-kondo/config '{:linters {:misplaced-async-metadata {:level :off}
                                 :joyride/promise-as-test {:level :warning}}}}
  (:require ["vscode" :as vscode]
            [cljs.test :refer [deftest is]]
            [promesa.core :as p]))

(defn exists?+ [x] (js/Promise.resolve x))

;; Reported: a promise call as a test

(defn if-test [x]
  (if (exists?+ x) ; R
    :yes
    :no))

(defn if-not-test [x]
  (if-not (exists?+ x) :no :yes)) ; R

(defn when-test [x]
  (when (exists?+ x) ; R
    :yes))

(defn when-not-test [x]
  (when-not (vscode/workspace.fs.stat x) ; R
    :missing))

(defn cond-test [x]
  (cond
    (exists?+ x) :yes ; R
    :else :no))

(defn and-or-args [x]
  [(and (exists?+ x) ; R
        :yes)
   (or (.then (exists?+ x) boolean) ; R
       :no)])

(defn threaded-test [x]
  (if (-> x exists?+) ; R
    :yes
    :no))

;; Reported: a promise fn where a predicate goes

(deftest assertion
  (is (exists?+ 1))) ; R

(defn assertion-in-a-fn [x]
  (is (exists?+ x) "exists")) ; R

(defn predicates [xs arr dir]
  [(filter exists?+ xs) ; R
   (filterv (^:async fn [x] x) xs) ; R
   (remove (complement exists?+) xs) ; R
   (some exists?+ xs) ; R
   (every? (fn [x] (exists?+ x)) xs) ; R
   (keep #(vscode/workspace.fs.stat %) xs) ; R
   (filter (partial exists?+ dir) xs) ; R
   (filter (comp not exists?+) xs) ; R
   (filter (fn [x] (when x (p/resolved x))) xs) ; R
   (->> xs (filter (^:async fn [x] x))) ; R
   (.filter arr exists?+) ; R
   (-> arr (.some (^:async fn [x] x)))]) ; R

;; Not reported

(deftest assertion-on-a-value
  (is (= 1 (inc 0))))

(defn ^:async awaited-assertion+ [x]
  (is (await (exists?+ x))))

(defn ^:async awaited-test+ [x]
  (when (await (exists?+ x))
    :yes))

(defn last-arg-of-or+ [x]
  (or nil (exists?+ x)))

(defn promesa-predicate [x]
  (when (p/promise? x)
    :promise))

(defn plain-predicates [xs]
  [(filter odd? xs)
   (remove #(odd? %) xs)
   (some (fn [x] (when (pos? x) x)) xs)])

(defn misplaced-async-meta [xs]
  [(filter (fn ^:async [x] x) xs)
   (filter ^:async (fn [x] x) xs)])

(defn async-fn-bound-first [xs]
  (let [check (^:async fn [x] x)]
    (filter check xs)))
