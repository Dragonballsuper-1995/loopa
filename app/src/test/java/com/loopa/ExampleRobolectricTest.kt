package com.loopa

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.loopa.app.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Loopa", appName)
    }

    @Test
    fun `verify catalog strings loaded`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Discover", context.getString(R.string.nav_discover))
        assertEquals("Search", context.getString(R.string.nav_search))
        assertEquals("My Lists", context.getString(R.string.nav_my_lists))
        assertEquals("Settings", context.getString(R.string.nav_settings))
    }
}
