package com.ghhccghk.yadeahook.hooks

import android.content.Context
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Looper
import android.view.View
import android.widget.ImageView
import com.ghhccghk.yadeahook.settings.SkinSlot
import com.ghhccghk.yadeahook.settings.YadeaSettingsRepository
import com.ghhccghk.yadeahook.skin.SkinAnimation
import com.ghhccghk.yadeahook.skin.SkinFiles
import com.ghhccghk.yadeahook.theme.SystemNightModeReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.util.WeakHashMap

internal class SkinRuntime(
    private val context: Context,
    private val settings: YadeaSettingsRepository,
    private val hostDark: () -> Boolean,
    private val openFile: (String) -> InputStream,
    private val pausePag: Method?,
    private val report: (String, Throwable?) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cacheLock = Mutex()
    private val cache = SkinFiles.cache(context)
    private val bindings = WeakHashMap<ImageView, Binding>()
    private val pagOwners = WeakHashMap<View, WeakReference<ImageView>>()
    private val failures = mutableSetOf<String>()
    private val verified = mutableMapOf<String, Pair<Long, Long>>()
    private var settingsSnapshot = settings.readSkinSettings()
    private var followSystem = settings.readFollowSystemNightMode()
    private var resolving = false
    private var replaying = false
    private var painting = false
    private var closed = false

    fun start() {
        scope.launch {
            combine(settings.observeSkinSettings(), settings.observeFollowSystemNightMode()) { skin, follow ->
                skin to follow
            }.collect {
                if (it.first != settingsSnapshot || it.second != followSystem) {
                    settingsSnapshot = it.first
                    followSystem = it.second
                    reconcile()
                    prune()
                }
            }
        }
        prune()
    }

    fun bind(view: ImageView, pag: View?, dynamic: Boolean, request: HostImageRequest): Boolean {
        if (!onMain() || closed || replaying) return false
        val old = bindings[view]
        val slot = select(view, dynamic)
        if (old?.slot == slot && old != null && old.dynamic == dynamic) {
            if (pag != null && old.pag?.get() !== pag) {
                releasePag(old)
                old.pag = WeakReference(pag)
                if (old.drawable != null) hidePag(view, old)
            }
            old.request = request
            return old.drawable != null
        }
        if (old != null) release(view, old, restoreHost = false)
        val binding = Binding(slot, dynamic, request, pag?.let(::WeakReference) ?: old?.pag)
        bindings[view] = binding
        if (slot != null) decode(view, binding, slot)
        return false
    }

    fun blocksImage(view: ImageView): Boolean = onMain() && !painting && !replaying &&
        bindings[view]?.drawable != null

    fun blocksPag(view: View): Boolean = onMain() && !painting && !replaying &&
        pagOwners[view]?.get()?.let { bindings[it]?.drawable != null } == true

    fun reconcile() {
        if (!onMain() || closed || resolving || replaying || bindings.isEmpty()) return
        resolving = true
        try {
            for ((view, binding) in bindings.toList()) {
                val slot = select(view, binding.dynamic)
                if (binding.slot == slot) continue
                release(view, binding, restoreHost = true)
                bind(view, binding.pag?.get(), binding.dynamic, binding.request)
            }
        } finally {
            resolving = false
        }
    }

    private fun select(view: ImageView, dynamic: Boolean): SkinSlot? {
        if (!settingsSnapshot.enabled || (dynamic && !settingsSnapshot.dynamicImages)) return null
        val night = if (followSystem) {
            SystemNightModeReader.isNight(SystemNightModeReader.readUiMode { context.resources.configuration.uiMode })
        } else {
            try {
                hostDark()
            } catch (cause: Exception) {
                failOnce("host mode", cause)
                SystemNightModeReader.isNight(view.resources.configuration.uiMode)
            }
        }
        return settingsSnapshot.selectedSlot(night)
    }

    private fun decode(view: ImageView, binding: Binding, slot: SkinSlot) {
        val target = WeakReference(view)
        val width = view.width
        val height = view.height
        val targetEdge = maxOf(width, height).takeIf { it > 0 }?.coerceIn(256, SkinFiles.MAX_EDGE)
            ?: SkinFiles.MAX_EDGE
        binding.job = scope.launch {
            try {
                val drawable = withContext(Dispatchers.IO) {
                    cacheLock.withLock { SkinFiles.decode(cached(slot), targetEdge) }
                }
                val image = target.get() ?: return@launch
                if (bindings[image] === binding && !closed) show(image, binding, drawable)
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                failed(target.get(), binding, cause)
            } catch (cause: OutOfMemoryError) {
                failed(target.get(), binding, cause)
            }
        }
    }

    private fun cached(slot: SkinSlot): File {
        require(SkinFiles.uri(slot.token) == slot.uri)
        val file = File(cache, slot.token + ".skin")
        val stamp = file.length() to file.lastModified()
        if (!file.isFile || (verified[slot.token] != stamp && !SkinFiles.matchesCache(file, slot.token))) {
            SkinFiles.readIntoCache(slot, file, openFile)
        }
        verified[slot.token] = file.length() to file.lastModified()
        return file
    }

    private fun failed(view: ImageView?, binding: Binding, cause: Throwable) {
        failOnce("skin " + binding.slot?.token, cause)
        if (view != null && bindings[view] === binding && binding.original != null) {
            release(view, binding, restoreHost = true)
        }
    }

    private fun show(view: ImageView, binding: Binding, drawable: Drawable) {
        binding.original = OriginalImage(view.drawable, view.scaleType, view.visibility)
        binding.drawable = drawable
        paint {
            hidePag(view, binding)
            view.visibility = View.VISIBLE
            view.scaleType = ImageView.ScaleType.CENTER_CROP
            view.setImageDrawable(drawable)
        }
        if (drawable is AnimatedImageDrawable) {
            binding.animation = SkinAnimation(view, drawable).also { it.bind() }
        }
        if (reportedSkins.add(binding.slot?.token)) {
            report("Skin applied: " + binding.slot?.token, null)
        }
    }

    private fun hidePag(view: ImageView, binding: Binding) {
        val pag = binding.pag?.get() ?: return
        binding.pagVisibility = pag.visibility
        pagOwners[pag] = WeakReference(view)
        paint {
            pausePag?.invoke(pag)
            pag.visibility = View.GONE
        }
    }

    private fun releasePag(binding: Binding) {
        val pag = binding.pag?.get() ?: return
        if (pagOwners.remove(pag) != null) {
            paint { pag.visibility = binding.pagVisibility }
        }
    }

    private fun release(view: ImageView, binding: Binding, restoreHost: Boolean) {
        bindings.remove(view)
        binding.job?.cancel()
        binding.animation?.dispose()
        releasePag(binding)
        binding.original?.let { original ->
            paint {
                view.visibility = original.visibility
                view.scaleType = original.scaleType
                view.setImageDrawable(original.drawable)
            }
            if (restoreHost) replay(view, binding)
        }
    }

    private fun replay(view: ImageView, binding: Binding) {
        replaying = true
        try {
            binding.request.invoke(view, binding.pag?.get())
        } catch (cause: Exception) {
            failOnce("host image restore", cause)
        } finally {
            replaying = false
        }
    }

    private inline fun paint(block: () -> Unit) {
        val previous = painting
        painting = true
        try {
            block()
        } finally {
            painting = previous
        }
    }

    private fun prune() {
        val keep = setOf(settingsSnapshot.lightTokenNormalized, settingsSnapshot.darkTokenNormalized)
        scope.launch(Dispatchers.IO) {
            cacheLock.withLock {
                cache.listFiles()?.filter { it.extension == "skin" && it.nameWithoutExtension !in keep }
                    ?.forEach { it.delete() }
                verified.keys.retainAll(keep)
            }
        }
    }

    private fun failOnce(key: String, cause: Throwable) {
        if (failures.add(key)) report("Skin fallback: " + key, cause)
    }

    private val reportedSkins = mutableSetOf<String?>()

    fun shutdown() {
        closed = true
        scope.cancel()
        for ((view, binding) in bindings.toList()) release(view, binding, restoreHost = true)
        pagOwners.clear()
    }

    private fun onMain() = Looper.myLooper() == Looper.getMainLooper()

    private class Binding(
        val slot: SkinSlot?,
        val dynamic: Boolean,
        var request: HostImageRequest,
        var pag: WeakReference<View>?,
    ) {
        var job: Job? = null
        var drawable: Drawable? = null
        var animation: SkinAnimation? = null
        var original: OriginalImage? = null
        var pagVisibility = View.GONE
    }

    private data class OriginalImage(val drawable: Drawable?, val scaleType: ImageView.ScaleType, val visibility: Int)
}

internal class HostImageRequest(
    private val method: Method,
    owner: Any?,
    private val trailing: Array<Any?>,
    private val usesPag: Boolean,
) {
    private val owner = WeakReference(owner)

    fun invoke(view: ImageView, pag: View?) {
        val instance = owner.get() ?: return
        val prefix = if (usesPag) arrayOf<Any?>(view, pag) else arrayOf<Any?>(view)
        val args = prefix.plus(elements = trailing)
        method.invoke(instance, *args)
    }
}
