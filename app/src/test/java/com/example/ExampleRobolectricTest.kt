package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppConstants
import com.example.data.model.ServiceCatalog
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
    fun `app resources and service catalog match Galilo Urban Company requirements`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Galilo Urban Company", context.getString(R.string.app_name))
        assertEquals("Yeshwanthpur, Bangalore, India", context.getString(R.string.service_area))
        assertEquals("8936808823", context.getString(R.string.support_phone))
        assertEquals(AppConstants.CONTACT_NUMBER, "8936808823")

        val expectedServices = setOf(
            "Home Cleaning",
            "Bathroom Cleaning",
            "Kitchen Cleaning",
            "Sofa Cleaning",
            "Deep Cleaning",
            "Office Cleaning",
            "Sanitization"
        )
        assertEquals(7, ServiceCatalog.services.size)
        assertTrue(ServiceCatalog.services.map { it.name }.toSet() == expectedServices)
    }
}
