(ns joyride.sci
  (:require
   ["fs" :as fs]
   ["module" :as module]
   ["path" :as path]
   ["vscode" :as vscode]
   [clojure.string :as str]
   [clojure.zip]
   [goog.math.Long]
   [goog.object :as gobject]
   [joyride.config :as conf]
   [joyride.db :as db]
   [joyride.flare :as flare]
   [joyride.output :as output]
   [joyride.printing :as printing]
   [joyride.repl-utils :as repl-utils]
   [joyride.sci.fs :as sci-fs]
   [joyride.vscode-utils :as vscode-utils]
   [sci.configs.cljs.test :as cljs-test-config]
   [sci.configs.cljs.pprint :as cljs-pprint-config]
   [sci.configs.funcool.promesa :as promesa-config]
   [sci.core :as sci]
   [sci.ctx-store :as store]
   [rewrite-clj.node]
   [rewrite-clj.parser]
   [rewrite-clj.zip]
   [replicant.dom]))

(sci/alter-var-root sci/print-newline (constantly true)) ; Dodging strange issue with `println`
                                                         ; not printing the trailing newline in release builds
                                                         ; https://github.com/BetterThanTomorrow/joyride/issues/253
(sci/alter-var-root sci/print-fn (constantly *print-fn*))
(sci/alter-var-root sci/print-err-fn (constantly *print-err-fn*))

(def core-ns (sci/create-ns 'joyride.core nil))
(def flare-ns (sci/create-ns 'joyride.flare nil))

(defn- ns->path [namespace ext]
  (-> (str namespace)
      (munge)
      (str/replace  "." "/")
      (str ext)))

(defn- source-script-by-ns-with-ext [namespace ext]
  (let [ns-path (ns->path namespace ext)
        path-if-exists (fn [search-path]
                         (let [file-path (path/join search-path ns-path)]
                           (when (fs/existsSync file-path)
                             file-path)))
        ;; workspace first, then user - the and is a nil check for no workspace
        path-to-load (first (keep #(and % (path-if-exists %))
                                  [(conf/workspace-abs-src-path)
                                   (conf/workspace-abs-scripts-path)
                                   (conf/user-abs-src-path)
                                   (conf/user-abs-scripts-path)]))]
    (when path-to-load
      {:file ns-path
       :path-to-load path-to-load
       :source (str (fs/readFileSync path-to-load))})))

(defn source-script-by-ns [namespace]
  (or (source-script-by-ns-with-ext namespace ".cljs")
      (source-script-by-ns-with-ext namespace ".cljc")))

(def ^:private extension-namespace-prefix "ext://")

(defn- extract-extension-name [namespace]
  (subs namespace (count extension-namespace-prefix)))

(defn- active-extension? [namespace]
  (when (.startsWith namespace extension-namespace-prefix)
    (let [[extension-name _module-name] (.split (extract-extension-name namespace) "$")
          extension (vscode/extensions.getExtension extension-name)]
      (and extension
           (.-isActive extension)))))

(defn- extension-module [namespace]
  (let [[extension-name module-name] (.split (extract-extension-name namespace) "$")
        extension (vscode/extensions.getExtension extension-name)]
    (when extension
      (when-let [exports (.-exports extension)]
        (if module-name
          (gobject/getValueByKeys exports (.split module-name "."))
          exports)))))

(defn require* [from-ns lib {:keys [reload]}]
  (let [from-path (if (.startsWith lib "/")
                    ""
                    (:path-to-load (source-script-by-ns from-ns)))
        req (module/createRequire (path/resolve (or from-path "./script.cljs")))
        resolved (.resolve req lib)]
    (when reload
      (aset (.-cache req) resolved js/undefined))
    (js/require resolved)))

(def zns (sci/create-ns 'clojure.zip nil))

(def zip-namespace
  (sci/copy-ns clojure.zip zns))

(def rzns (sci/create-ns 'rewrite-clj.zip))
(def rewrite-clj-zip-ns (sci/copy-ns rewrite-clj.zip rzns))

(def rpns (sci/create-ns 'rewrite-clj.parser))
(def rewrite-clj-parser-ns (sci/copy-ns rewrite-clj.parser rpns))

(def rnns (sci/create-ns 'rewrite-clj.node))
(def rewrite-clj-node-ns (sci/copy-ns rewrite-clj.node rnns))

(def rns (sci/create-ns 'replicant.dom))
(def replicant-dom-ns (sci/copy-ns replicant.dom rns))

(def core-namespace (sci/create-ns 'clojure.core nil))

(def pst-nyip (fn [_] (throw (js/Error. "pst not yet implemented"))))

(def !last-ns (volatile! @sci/ns))

(defn- http-url?
  [s]
  (or (str/starts-with? s "http://")
      (str/starts-with? s "https://")))

(defn- ^:async fetch-text+
  "Fetches `url` and returns a promise of its body text. Rejects on a non-ok response."
  [url]
  (let [response (await (js/fetch url))]
    (when-not (.-ok response)
      (throw (js/Error. (str "HTTP " (.-status response) " for " url))))
    (await (.text response))))

(defn ^:async slurp+
  "Asynchronously returns string contents of `path-or-url`.
   http(s) URLs are fetched; other paths use vscode.workspace.fs
   (relative paths resolve from the workspace root).
   Returns a promise."
  [path-or-url]
  (if (http-url? path-or-url)
    (await (fetch-text+ path-or-url))
    (await (vscode-utils/vscode-read-uri+ (vscode-utils/as-workspace-abs-path path-or-url)))))

(defn- ^:async load-file+
  "Asynchronously evaluate the content of the file at `file-path`.
   Relative paths are resolved relative to the workspace root.
   Returns a promise."
  [file-path]
  (let [absolute-path (vscode-utils/as-workspace-abs-path file-path)
        source (await (slurp+ absolute-path))
        result (sci/binding [sci/ns @!last-ns]
                 (sci/with-bindings {sci/file absolute-path}
                   (:val (sci/eval-string+ (store/get-ctx) source))))]
    (await result)))

#_{:clj-kondo/ignore [:deprecated-var]}
(def joyride-core
  {'*file* sci/file
   'extension-context (sci/copy-var db/extension-context core-ns)
   'invoked-script (sci/copy-var db/invoked-script core-ns)
   'output-channel (sci/copy-var db/output-channel core-ns)
   'output-terminal (sci/copy-var output/output-terminal core-ns)
   'js-properties repl-utils/instance-properties
   'user-joyride-dir (conf/user-abs-joyride-path)
   'slurp (sci/copy-var slurp+ core-namespace)
   'load-file (sci/copy-var load-file+ core-namespace)})

(def joyride-flare
  {'flare!+ (sci/copy-var flare/flare!+ flare-ns)
   'close! (sci/copy-var flare/close! flare-ns)
   'close-all! (sci/copy-var flare/close-all! flare-ns)
   'ls (sci/copy-var flare/ls flare-ns)
   'get-flare (sci/copy-var flare/get-flare flare-ns)
   'post-message!+ (sci/copy-var flare/post-message!+ flare-ns)})

(def goog-math-long-namespace
  {'getMaxValue goog.math.Long/getMaxValue
   'getMinValue goog.math.Long/getMinValue
   'getZero goog.math.Long/getZero
   'getOne goog.math.Long/getOne
   'fromInt goog.math.Long/fromInt
   'fromNumber goog.math.Long/fromNumber
   'fromString goog.math.Long/fromString})

(store/reset-ctx!
 (sci/init {:classes {'js (doto goog/global
                            (aset "require" js/require))
                      'goog.math.Long goog.math.Long
                      'Math js/Math
                      :allow :all}
            :unrestricted true ;; allows mutating and set!-ing all vars from inside SCI
            :features #{:joyride :cljs}
            :namespaces {'clojure.core {'IFn (sci/copy-var IFn core-namespace)
                                        'tap> (sci/copy-var tap> core-namespace)
                                        'add-tap (sci/copy-var add-tap core-namespace)
                                        'remove-tap (sci/copy-var remove-tap core-namespace)
                                        'uuid (sci/copy-var uuid core-namespace)
                                        'write-all (sci/copy-var write-all core-namespace)
                                        'MapEntry (sci/copy-var MapEntry core-namespace)
                                        'Keyword (sci/copy-var Keyword core-namespace)
                                        'Symbol (sci/copy-var Symbol core-namespace)
                                        'PersistentVector (sci/copy-var PersistentVector core-namespace)
                                        'Cons (sci/copy-var Cons core-namespace)
                                        'EmptyList (sci/copy-var EmptyList core-namespace)
                                        'List (sci/copy-var List core-namespace)
                                        'PersistentArrayMap (sci/copy-var PersistentArrayMap core-namespace)
                                        'PersistentHashMap (sci/copy-var PersistentHashMap core-namespace)
                                        'PersistentTreeMap (sci/copy-var PersistentTreeMap core-namespace)
                                        'Subvec (sci/copy-var Subvec core-namespace)
                                        'PersistentHashSet (sci/copy-var PersistentHashSet core-namespace)
                                        'PersistentTreeSet (sci/copy-var PersistentTreeSet core-namespace)}
                         'clojure.zip zip-namespace
                         'clojure.repl {'pst pst-nyip}
                         'cljs.test cljs-test-config/cljs-test-namespace
                         'cljs.pprint cljs-pprint-config/cljs-pprint-namespace
                         'promesa.core promesa-config/promesa-namespace
                         'joyride.core joyride-core
                         'joyride.flare joyride-flare
                         'rewrite-clj.zip rewrite-clj-zip-ns
                         'rewrite-clj.parser rewrite-clj-parser-ns
                         'rewrite-clj.node rewrite-clj-node-ns
                         'babashka.fs sci-fs/fs-namespace
                         'replicant.dom replicant-dom-ns
                         'goog.math.Long goog-math-long-namespace}
            :ns-aliases '{clojure.test cljs.test
                          cljs.repl clojure.repl}
            :load-fn (fn [{:keys [ns libname opts]}]
                       (cond
                         (symbol? libname)
                         (source-script-by-ns libname)
                         (string? libname) ;; node built-in or npm library
                         (cond
                           (= "vscode" libname)
                           (do (sci/add-class! (store/get-ctx) 'vscode vscode)
                               (sci/add-import! (store/get-ctx) ns 'vscode (:as opts))
                               {:handled true})

                           (active-extension? libname)
                           (let [module (extension-module libname)
                                 munged-ns (symbol (munge libname))
                                 refer (:refer opts)]
                             (sci/add-class! (store/get-ctx) munged-ns module)
                             (sci/add-import! (store/get-ctx) ns munged-ns (:as opts))
                             (when refer
                               (doseq [sym refer]
                                 (let [prop (gobject/get module sym)
                                       sub-sym (symbol (str munged-ns "$" sym))]
                                   (sci/add-class! (store/get-ctx) sub-sym prop)
                                   (sci/add-import! (store/get-ctx) ns sub-sym sym))))
                             {:handled true})

                           :else
                           (let [mod (require* ns libname opts)
                                 ns-sym (symbol libname)]
                             (sci/add-class! (store/get-ctx) ns-sym mod)
                             (sci/add-import! (store/get-ctx) ns ns-sym
                                              (or (:as opts)
                                                  ns-sym))
                             {:handled true}))))}))

(defn- wrap-print-fn [_output-type delegate append-fn]
  (fn [message]
    #_(js/console.log "wrap-print-fn" _output-type "message:" (pr-str message))
    (when (some? message)
      (append-fn message))
    (when delegate
      (delegate message))))

(defn get-eval-config
  "Returns the `joyride.lm` limits for printed evaluation results, as `:max-length` and `:max-depth`."
  []
  (let [config (vscode/workspace.getConfiguration "joyride.lm")]
    {:max-length (.get config "evaluationResultsMaxLength")
     :max-depth (.get config "evaluationResultsMaxDepth")}))

(defn print-fallback-opts
  "Returns `printing/value->str` fallback limits from the `joyride.lm` result settings,
   or no limits, so the defaults apply, when the settings can't be read."
  []
  (try
    (let [{:keys [max-length max-depth]} (get-eval-config)]
      {:fallback-length max-length
       :fallback-level max-depth})
    (catch :default _
      {})))

(defn thenable?
  "True when `x` has a `then` function, as a native promise and promesa's own promise both have."
  [x]
  (fn? (some-> x .-then)))

(defn- echo-result!
  "Appends `res` to Joyride's output, with the output `context`. A thenable is appended when it settles,
   as `#<Promise …>` within the `joyride.lm` result limits, or as its rejection. Returns `nil` without waiting."
  [res context]
  (let [{:keys [fallback-length fallback-level] :as opts} (print-fallback-opts)]
    (if (thenable? res)
      (-> (js/Promise.resolve res)
          (.then (fn [v]
                   (output/append-promise-result! (printing/value->str v (assoc opts
                                                                                :print-length fallback-length
                                                                                :print-level fallback-level))
                                                  context))
                 (fn [e]
                   (output/append-line-eval-err! (printing/error-message e) context)))
          (.catch (fn [e]
                    (try
                      (output/append-line-eval-err! (printing/error-message e) context)
                      (catch :default _
                        (js/console.error "Joyride: Could not echo the result:" e))))))
      (output/append-eval-result! (printing/value->str res opts) context))
    nil))

(defn- call-echoing-error!
  "Calls `f`. Appends what it throws to Joyride's output, with the output `context`, and rethrows it."
  [f context]
  (try
    (f)
    (catch :default e
      (output/append-line-eval-err! (printing/error-message e) context)
      (throw e))))

(defn eval-string
  "Evaluates the forms in `s`, starting in the SCI namespace `start-ns`, or in the last namespace.
   The namespace the evaluation ends in becomes the last namespace. What the evaluation prints, its
   result and its errors are echoed with the output `context` of the evaluation."
  ([s]
   (eval-string s @!last-ns))
  ([s start-ns]
   (eval-string s start-ns nil))
  ([s start-ns context]
   (sci/binding [sci/ns start-ns
                 sci/print-fn (wrap-print-fn "stdout" @sci/print-fn #(output/append-eval-out! % context))
                 sci/print-err-fn (wrap-print-fn "stderr" @sci/print-err-fn #(output/append-eval-err! % context))]
     (let [reader (sci/reader (str s))]
       (loop [res nil]
         (let [form (call-echoing-error! #(sci/parse-next (store/get-ctx) reader) context)]
           (if (= :sci.core/eof form)
             (do
               (vreset! !last-ns @sci/ns)
               (echo-result! res context)
               res)
             (recur (call-echoing-error! #(sci/eval-form (store/get-ctx) form) context)))))))))

