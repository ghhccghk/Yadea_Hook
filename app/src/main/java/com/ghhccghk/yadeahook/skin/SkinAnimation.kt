package com.ghhccghk.yadeahook.skin

import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.view.View
import android.view.ViewTreeObserver
import android.widget.ImageView
import androidx.annotation.RequiresApi
import java.lang.ref.WeakReference

internal class SkinAnimation(
    view: ImageView,
    private val drawable: AnimatedImageDrawable,
) : View.OnAttachStateChangeListener, ViewTreeObserver.OnGlobalLayoutListener,
    ViewTreeObserver.OnWindowFocusChangeListener {
    private val image = WeakReference(view)
    private var observer: WeakReference<ViewTreeObserver>? = null
    private var removeVisibilityListener: (() -> Unit)? = null

    fun bind() {
        val view = image.get() ?: return
        view.addOnAttachStateChangeListener(this)
        if (view.isAttachedToWindow) onViewAttachedToWindow(view)
    }

    fun dispose() {
        image.get()?.removeOnAttachStateChangeListener(this)
        detach()
    }

    override fun onViewAttachedToWindow(v: View) {
        observer = WeakReference(v.viewTreeObserver.also {
            it.addOnGlobalLayoutListener(this)
            it.addOnWindowFocusChangeListener(this)
        })
        if (Build.VERSION.SDK_INT >= 34) {
            removeVisibilityListener = WindowVisibility.listen(v.viewTreeObserver, ::update)
        }
        update()
    }

    override fun onViewDetachedFromWindow(v: View) = detach()

    private fun detach() {
        observer?.get()?.takeIf { it.isAlive }?.let {
            it.removeOnGlobalLayoutListener(this)
            it.removeOnWindowFocusChangeListener(this)
        }
        removeVisibilityListener?.invoke()
        removeVisibilityListener = null
        observer = null
        drawable.stop()
    }

    override fun onGlobalLayout() = update()
    override fun onWindowFocusChanged(hasFocus: Boolean) = update()

    private fun update() {
        val view = image.get()
        if (view != null && view.drawable === drawable && view.isAttachedToWindow && view.isShown &&
            view.windowVisibility == View.VISIBLE
        ) {
            if (!drawable.isRunning) drawable.start()
        } else if (drawable.isRunning) {
            drawable.stop()
        }
    }

    @RequiresApi(34)
    private object WindowVisibility {
        fun listen(observer: ViewTreeObserver, update: () -> Unit): () -> Unit {
            val weakObserver = WeakReference(observer)
            val listener = ViewTreeObserver.OnWindowVisibilityChangeListener { update() }
            observer.addOnWindowVisibilityChangeListener(listener)
            return {
                weakObserver.get()?.takeIf { it.isAlive }?.removeOnWindowVisibilityChangeListener(listener)
            }
        }
    }
}
