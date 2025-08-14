package io.github.longpressrecents

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.View
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MenuOnRecentsHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        when (lpparam.packageName) {
            "android" -> {
                try {
                    hookPhoneWindowManager(lpparam)
                    XposedBridge.log("[LongPressRecentsMenu] Hooked PhoneWindowManager in system_server")
                } catch (t: Throwable) {
                    XposedBridge.log("[LongPressRecentsMenu] Failed to hook system_server: ${t.message}")
                }
            }
            "com.android.systemui", "com.oplus.systemui" -> {
                try {
                    hookSystemUiRecentsLongClick(lpparam)
                    XposedBridge.log("[LongPressRecentsMenu] Hooked SystemUI (${lpparam.packageName}) for recents long-click")
                } catch (t: Throwable) {
                    XposedBridge.log("[LongPressRecentsMenu] Failed to hook SystemUI: ${t.message}")
                }
            }
        }
    }

    private fun hookPhoneWindowManager(lpparam: XC_LoadPackage.LoadPackageParam) {
        val candidates = arrayOf(
            "com.android.server.policy.PhoneWindowManager",
            "com.oplus.android.server.policy.OplusPhoneWindowManager",
            "com.android.server.policy.OplusPhoneWindowManager"
        )

        var hookedAny = false
        for (clazzName in candidates) {
            try {
                val policyClass = XposedHelpers.findClass(clazzName, lpparam.classLoader)
                hookPolicyClass(lpparam, policyClass)
                XposedBridge.log("[LongPressRecentsMenu] Hooked policy class: $clazzName")
                hookedAny = true
                break
            } catch (_: Throwable) {
                // try next class
            }
        }
        if (!hookedAny) {
            XposedBridge.log("[LongPressRecentsMenu] Failed to find a policy class to hook")
        }
    }

    private fun hookPolicyClass(
        lpparam: XC_LoadPackage.LoadPackageParam,
        policyClass: Class<*>
    ) {
        val state = RecentsLongPressState()

        // Try interceptKeyBeforeQueueing(KeyEvent, int)
        try {
            XposedHelpers.findAndHookMethod(
                policyClass,
                "interceptKeyBeforeQueueing",
                KeyEvent::class.java,
                Integer.TYPE,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val event = param.args[0] as? KeyEvent ?: return
                        if (event.keyCode != KeyEvent.KEYCODE_APP_SWITCH) return
                        XposedBridge.log("[LongPressRecentsMenu] interceptKeyBeforeQueueing action=${event.action}")
                        when (event.action) {
                            KeyEvent.ACTION_DOWN -> {
                                if (!state.isDown) {
                                    state.isDown = true
                                    state.hasTriggered = false
                                    state.suppressUntilUp = false
                                    state.scheduleTrigger()
                                }
                                if (state.suppressUntilUp) {
                                    // consume by returning non-zero? We'll also consume in dispatching
                                }
                            }
                            KeyEvent.ACTION_UP -> {
                                state.cancelTrigger()
                                val wasTriggered = state.hasTriggered
                                state.reset()
                                if (wasTriggered) {
                                    // consume in dispatching hook
                                }
                            }
                        }
                    }
                }
            )
            XposedBridge.log("[LongPressRecentsMenu] Hooked interceptKeyBeforeQueueing on ${policyClass.name}")
        } catch (t: Throwable) {
            XposedBridge.log("[LongPressRecentsMenu] Could not hook interceptKeyBeforeQueueing: ${t.message}")
        }

        // interceptKeyBeforeDispatching(WindowState, KeyEvent, int)
        try {
            val wmpWindowState = XposedHelpers.findClass(
                "com.android.server.policy.WindowManagerPolicy\$WindowState",
                lpparam.classLoader
            )
            XposedHelpers.findAndHookMethod(
                policyClass,
                "interceptKeyBeforeDispatching",
                wmpWindowState,
                KeyEvent::class.java,
                Integer.TYPE,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val event = param.args[1] as? KeyEvent ?: return
                        if (event.keyCode != KeyEvent.KEYCODE_APP_SWITCH) return
                        XposedBridge.log("[LongPressRecentsMenu] interceptKeyBeforeDispatching action=${event.action}")
                        when (event.action) {
                            KeyEvent.ACTION_DOWN -> {
                                if (!state.isDown) {
                                    state.isDown = true
                                    state.hasTriggered = false
                                    state.suppressUntilUp = false
                                    state.scheduleTrigger()
                                }
                                if (state.suppressUntilUp) {
                                    param.result = -1L
                                }
                            }
                            KeyEvent.ACTION_UP -> {
                                state.cancelTrigger()
                                val wasTriggered = state.hasTriggered
                                state.reset()
                                if (wasTriggered) {
                                    param.result = -1L
                                }
                            }
                            else -> {
                                if (state.suppressUntilUp) {
                                    param.result = -1L
                                }
                            }
                        }
                    }
                }
            )
            XposedBridge.log("[LongPressRecentsMenu] Hooked interceptKeyBeforeDispatching on ${policyClass.name}")
        } catch (t: Throwable) {
            XposedBridge.log("[LongPressRecentsMenu] Could not hook interceptKeyBeforeDispatching: ${t.message}")
        }
    }

    private fun hookSystemUiRecentsLongClick(lpparam: XC_LoadPackage.LoadPackageParam) {
        val possibleClassNames = arrayOf(
            "com.android.systemui.statusbar.navigationbar.buttons.KeyButtonView",
            "com.android.systemui.statusbar.policy.KeyButtonView",
            "com.android.systemui.navigationbar.buttons.KeyButtonView",
            "com.oplus.systemui.navigationbar.buttons.KeyButtonView",
            "com.oplusos.systemui.navigationbar.buttons.KeyButtonView"
        )

        var hooked = false
        for (name in possibleClassNames) {
            try {
                val kbvClass = XposedHelpers.findClass(name, lpparam.classLoader)
                try {
                    XposedHelpers.findAndHookMethod(
                        kbvClass,
                        "setCode",
                        Integer.TYPE,
                        object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val view = param.thisObject as View
                                val code = param.args[0] as Int
                                if (code == KeyEvent.KEYCODE_APP_SWITCH) {
                                    attachRecentsLongClickListener(view)
                                }
                            }
                        }
                    )
                    hooked = true
                } catch (_: Throwable) {
                    XposedHelpers.findAndHookMethod(
                        kbvClass,
                        "onAttachedToWindow",
                        object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val view = param.thisObject as View
                                val code = try {
                                    XposedHelpers.getIntField(param.thisObject, "mCode")
                                } catch (_: Throwable) {
                                    -1
                                }
                                if (code == KeyEvent.KEYCODE_APP_SWITCH) {
                                    attachRecentsLongClickListener(view)
                                }
                            }
                        }
                    )
                    hooked = true
                }
                if (hooked) break
            } catch (_: Throwable) {
                // try next class name
            }
        }

        if (!hooked) {
            XposedBridge.log("[LongPressRecentsMenu] Could not find KeyButtonView class in SystemUI")
        }
    }

    private fun attachRecentsLongClickListener(view: View) {
        try {
            view.isLongClickable = true
            view.setOnLongClickListener {
                KeyInjector.injectMenuKey()
                true
            }
        } catch (t: Throwable) {
            XposedBridge.log("[LongPressRecentsMenu] Failed to attach long-click listener: ${t.message}")
        }
    }

    private class RecentsLongPressState {
        private val handler: Handler = Handler(Looper.getMainLooper())
        private var pending: Runnable? = null

        @Volatile
        var isDown: Boolean = false

        @Volatile
        var hasTriggered: Boolean = false

        @Volatile
        var suppressUntilUp: Boolean = false

        fun scheduleTrigger() {
            cancelTrigger()
            val task = Runnable {
                if (isDown && !hasTriggered) {
                    hasTriggered = true
                    suppressUntilUp = true
                    KeyInjector.injectMenuKey()
                }
            }
            pending = task
            handler.postDelayed(task, 200L)
        }

        fun cancelTrigger() {
            pending?.let { handler.removeCallbacks(it) }
            pending = null
        }

        fun reset() {
            isDown = false
            hasTriggered = false
            suppressUntilUp = false
            cancelTrigger()
        }
    }
}

private object KeyInjector {
    fun injectMenuKey() {
        try {
            val now = SystemClock.uptimeMillis()
            val flags = KeyEvent.FLAG_FROM_SYSTEM or KeyEvent.FLAG_VIRTUAL_HARD_KEY
            val down = KeyEvent(
                now,
                now,
                KeyEvent.ACTION_DOWN,
                KeyEvent.KEYCODE_MENU,
                0,
                0,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                flags,
                InputDevice.SOURCE_KEYBOARD
            )
            val up = KeyEvent(
                now,
                now,
                KeyEvent.ACTION_UP,
                KeyEvent.KEYCODE_MENU,
                0,
                0,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                flags,
                InputDevice.SOURCE_KEYBOARD
            )

            val imClass = Class.forName("android.hardware.input.InputManager")
            val im = imClass.getDeclaredMethod("getInstance").invoke(null)
            val injectMethod = imClass.getMethod(
                "injectInputEvent",
                android.view.InputEvent::class.java,
                Integer.TYPE
            )
            injectMethod.invoke(im, down, 0)
            injectMethod.invoke(im, up, 0)
        } catch (t: Throwable) {
            XposedBridge.log("[LongPressRecentsMenu] injectMenuKey failed: ${t.message}")
        }
    }
}



