package com.finanzas.app

import com.finanzas.app.data.Account
import com.finanzas.app.data.Movement
import com.finanzas.app.data.TxType
import com.finanzas.app.data.computeBalances
import com.finanzas.app.notif.NotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CajitasAndBalancesTest {
    private val cajitas = listOf("Mío", "Compartida", "Ahorro")

    @Test fun moneyIntoCajita() {
        val m = NotificationParser.parseCajita("Nu", "Guardaste \$200.000 en tu Cajita Ahorro", cajitas)!!
        assertEquals(20_000_000L, m.amountCents)
        assertEquals(2, m.cajitaIndex)
        assertEquals(true, m.toCajita)
    }

    @Test fun moneyOutOfCajita() {
        val m = NotificationParser.parseCajita("Nu", "Retiraste \$50.000 de tu cajita Compartida", cajitas)!!
        assertEquals(1, m.cajitaIndex)
        assertEquals(false, m.toCajita)
    }

    @Test fun accentInsensitive() {
        val m = NotificationParser.parseCajita("Nu", "Moviste \$10.000 a tu cajita Mio", cajitas)!!
        assertEquals(0, m.cajitaIndex)
    }

    @Test fun unknownCajitaOrNotCajita() {
        assertNull(NotificationParser.parseCajita("Nu", "Guardaste \$10.000 en tu cajita Viaje", cajitas))
        assertNull(NotificationParser.parseCajita("Nu", "Compraste \$10.000 en EXITO", cajitas))
    }

    @Test fun balances() {
        val accounts = listOf(
            Account(id = 1, name = "Nu", initialBalanceCents = 100_000_00),
            Account(id = 7, name = "Ahorro", parentId = 1),
            Account(id = 2, name = "Nequi", initialBalanceCents = 10_000_00),
        )
        val movements = listOf(
            Movement(amountCents = 20_000_00, type = TxType.EXPENSE, category = "", description = "", source = "", timestamp = 0, accountId = 1),
            Movement(amountCents = 5_000_00, type = TxType.INCOME, category = "", description = "", source = "", timestamp = 0, accountId = 2),
            Movement(amountCents = 30_000_00, type = TxType.TRANSFER, category = "", description = "", source = "", timestamp = 0, accountId = 1, toAccountId = 7),
        )
        val b = computeBalances(accounts, movements)
        assertEquals(50_000_00L, b[1])
        assertEquals(30_000_00L, b[7])
        assertEquals(15_000_00L, b[2])
    }
}
