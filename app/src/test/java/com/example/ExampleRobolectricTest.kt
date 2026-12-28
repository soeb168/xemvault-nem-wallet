package com.example

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.copyToClipboard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `copyToClipboard marks secret entries as sensitive on API 33+`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    copyToClipboard(context, "Private Key NEM", "deadbeef", sensitive = true)
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = cm.primaryClip
    assertEquals("deadbeef", clip?.getItemAt(0)?.text?.toString())
    assertTrue(
      "Expected EXTRA_IS_SENSITIVE to be true",
      clip?.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true,
    )
  }
}
