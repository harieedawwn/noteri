package vn.noteri.feature.editor.objects

/**
 * One instance per thread. Object renderers are singletons that draw on the main thread, the editor's tile workers
 * and the thumbnail worker at the same time, so their scratch Paint/Path/Rect must not be shared (QA §II.2).
 */
internal class PerThread<T>(init: () -> T) {
    private val local: ThreadLocal<T> = ThreadLocal.withInitial(init)
    fun get(): T = local.get()!!
}
