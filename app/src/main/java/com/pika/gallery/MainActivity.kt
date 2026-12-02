package com.pika.gallery

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.pika.gallery.security.AppLock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.pika.gallery.ui.MainViewModel
import com.pika.gallery.ui.PikaRoot
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val vm: MainViewModel by viewModels()

    private val intentLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { vm.onIntentResult(it.resultCode == RESULT_OK) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Keep photos out of the recent-apps preview.
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { vm.intentRequests.collect { intentLauncher.launch(it) } }
                launch {
                    vm.messages.collect { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show() }
                }
            }
        }
        if (savedInstanceState == null) handleIntent(intent)
        setContent { PikaRoot(vm) }
    }

    override fun onStart() {
        super.onStart()
        AppLock.onAppShown()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) AppLock.onAppHidden()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (intent.action == Intent.ACTION_VIEW) vm.openExternal(data, intent.type)
    }
}
