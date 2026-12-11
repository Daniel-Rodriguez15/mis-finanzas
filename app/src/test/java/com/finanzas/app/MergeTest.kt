package com.finanzas.app

import com.finanzas.app.data.Merge
import com.finanzas.app.data.Movement
import com.finanzas.app.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MergeTest {
    private fun mv(id: Long, type: TxType, acc: Long?, source: String, desc: String = "", t: Long = id * 1000, cat: String = "", review: Boolean = true) =
        Movement(id = id, amountCents = 5_000_000, type = type, category = cat, description = desc, source = source, timestamp = t, accountId = acc, needsReview = review, rawText = "$source: $desc")

    @Test fun expensePlusIncomeBetweenOwnAccountsBecomesTransfer() {
        val r = Merge.merge(
            listOf(mv(1, TxType.EXPENSE, 1, "Nu", "Nequi"), mv(2, TxType.INCOME, 2, "Nequi", "ANA")),
            mapOf(1L to "Nu", 2L to "Nequi"),
        )
        assertEquals(TxType.TRANSFER, r.keep.type)
        assertEquals(1L, r.keep.accountId)
        assertEquals(2L, r.keep.toAccountId)
        assertEquals("Nu → Nequi", r.keep.description)
        assertFalse(r.keep.needsReview)
        assertEquals(listOf(2L), r.deleteIds)
    }

    @Test fun walletPlusBankKeepsTheBankOne() {
        val r = Merge.merge(listOf(mv(1, TxType.EXPENSE, null, "Google Wallet", "EXITO"), mv(2, TxType.EXPENSE, 1, "Nu", "EXITO CALLE 80")))
        assertEquals(2L, r.keep.id)
        assertEquals(1L, r.keep.accountId)
        assertEquals("EXITO CALLE 80", r.keep.description)
        assertEquals("Google Wallet + Nu", r.keep.source)
        assertEquals(1000L, r.keep.timestamp)
        assertEquals(listOf(1L), r.deleteIds)
    }

    @Test fun keepsAnExistingClassification() {
        val r = Merge.merge(listOf(mv(1, TxType.EXPENSE, 1, "Nu", "EXITO", cat = "Mercado", review = false), mv(2, TxType.EXPENSE, null, "Google Wallet")))
        assertEquals("Mercado", r.keep.category)
        assertFalse(r.keep.needsReview)
    }
}
