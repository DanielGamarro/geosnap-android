package com.geosnap.android.feature.auth.domain

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LoginValidatorTest {

    private val validator = LoginValidator()

    @Test
    fun `valid email and password pass validation`() {
        assertNull(validator.validateEmail("dev@geosnap.local"))
        assertNull(validator.validatePassword("Dev1234!"))
    }

    @Test
    fun `blank or malformed email returns error`() {
        assertNotNull(validator.validateEmail("   "))
        assertNotNull(validator.validateEmail("not-an-email"))
        assertNotNull(validator.validateEmail("a@b"))
    }

    @Test
    fun `email longer than 255 characters returns error`() {
        val longLocalPart = "a".repeat(250)
        assertNotNull(validator.validateEmail("$longLocalPart@geosnap.local"))
    }

    @Test
    fun `blank password or password over 72 UTF-8 bytes returns error`() {
        assertNotNull(validator.validatePassword(""))
        assertNotNull(validator.validatePassword("   "))
        // 73 bytes ASCII supera el límite de BCrypt en geosnap-backend.
        assertNotNull(validator.validatePassword("a".repeat(73)))
        // 37 caracteres 'ñ' ocupan 74 bytes UTF-8 aunque tengan solo 37 chars.
        assertNotNull(validator.validatePassword("ñ".repeat(37)))
    }
}
