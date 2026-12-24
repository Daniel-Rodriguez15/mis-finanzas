package com.finanzas.app

import com.finanzas.app.data.Account
import com.finanzas.app.data.BankCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankCatalogTest {
    @Test fun noRepeatedKeysOrApps() {
        assertEquals(BankCatalog.all.size, BankCatalog.all.map { it.key }.toSet().size)
        val apps = BankCatalog.all.mapNotNull { it.packageName }
        assertEquals(apps.size, apps.toSet().size)
    }

    @Test fun findsBankByAppOrName() {
        assertEquals("plata", BankCatalog.of(Account(name = "Mi plata", packageName = "dif.tech.plata"))?.key)
        assertEquals("plata", BankCatalog.of(Account(name = "Plata Pay"))?.key)
        assertNull(BankCatalog.of(Account(name = "Efectivo")))
        assertNull(BankCatalog.of(Account(name = "Nu", parentId = 1)))
    }

    @Test fun searchIgnoresAccents() {
        assertEquals(listOf("bogota"), BankCatalog.search("bogota").map { it.key })
        assertEquals(listOf("itau"), BankCatalog.search("itaú").map { it.key })
    }
}
