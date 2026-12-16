package com.example

import android.content.Context
import android.content.ComponentName
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Orbitchat", appName)
  }

  @Test
  fun `launcher uses the Orbitchat name and its branded adaptive icon`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pm = context.packageManager
    val info = pm.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
    assertEquals("Orbitchat", info.loadLabel(pm).toString())
    assertTrue(info.applicationInfo.icon in setOf(R.mipmap.ic_orbitchat, R.mipmap.ic_orbitchat_round))
    assertTrue(info.loadIcon(pm) is AdaptiveIconDrawable)
  }
}
