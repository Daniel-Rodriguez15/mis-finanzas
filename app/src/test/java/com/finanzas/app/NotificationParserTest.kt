package com.finanzas.app

import com.finanzas.app.data.TxType
import com.finanzas.app.notif.NotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParserTest {

    @Test fun amounts() {
        assertEquals(5_000_000L, NotificationParser.parseAmountCents("50.000"))
        assertEquals(125_000_050L, NotificationParser.parseAmountCents("1.250.000,50"))
        assertEquals(125_000_000L, NotificationParser.parseAmountCents("1,250,000.00"))
        assertEquals(5_050L, NotificationParser.parseAmountCents("50,5"))
        assertEquals(5_000_000L, NotificationParser.parseAmountCents("50000"))
        assertEquals(100_000L, NotificationParser.parseAmountCents("1.000"))
    }

    @Test fun nequiReceived() {
        val p = NotificationParser.parse("Nequi", "Recibiste \$20.000 de JUAN PEREZ.")!!
        assertEquals(2_000_000L, p.amountCents)
        assertEquals(TxType.INCOME, p.type)
        assertEquals("JUAN PEREZ", p.counterparty)
        assertEquals("Transferencias", p.category)
    }

    @Test fun nequiSentToSomeone() {
        val p = NotificationParser.parse("¡Listo!", "Enviaste \$15.500 a Maria Gomez desde tu Nequi")!!
        assertEquals(1_550_000L, p.amountCents)
        assertEquals(TxType.EXPENSE, p.type)
        assertEquals("Maria Gomez", p.counterparty)
    }

    @Test fun nameBeforeVerb() {
        val p = NotificationParser.parse("Nequi", "Carlos Ruiz te envió \$50.000")!!
        assertEquals(TxType.INCOME, p.type)
        assertEquals("Carlos Ruiz", p.counterparty)
    }

    @Test fun bankSmsPurchase() {
        val p = NotificationParser.parse(
            "85540",
            "Bancolombia: Compraste \$125.900,00 en EXITO CALLE 80 con tu T.Deb *1234, el 11/12/2026 a las 12:30.",
            requireBankKeyword = true,
        )!!
        assertEquals(12_590_000L, p.amountCents)
        assertEquals(TxType.EXPENSE, p.type)
        assertEquals("EXITO CALLE 80", p.counterparty)
        assertEquals("Mercado", p.category)
    }

    @Test fun nuPurchase() {
        val p = NotificationParser.parse("Compra aprobada", "Compraste \$32.000 en UBER con tu tarjeta Nu")!!
        assertEquals(TxType.EXPENSE, p.type)
        assertEquals("Transporte", p.category)
    }

    @Test fun ignoresOtpAndPromos() {
        assertNull(NotificationParser.parse("Nequi", "Tu código de seguridad es 123456 para pagar \$10.000"))
        assertNull(NotificationParser.parse("Rappi", "Aprovecha 50% de descuento en compras desde \$20.000"))
    }

    @Test fun smsWithoutBankIsIgnored() {
        assertNull(NotificationParser.parse("Pedro", "Me pagaste los \$20.000?", requireBankKeyword = true))
    }

    @Test fun noKeywordNoTransaction() {
        assertNull(NotificationParser.parse("Nequi", "Tu saldo es \$100.000"))
    }

    // Formato real de Nu y Nequi (Bre-B); los nombres son inventados
    @Test fun nuSentToNequi() {
        val p = NotificationParser.parse("Enviaste \$10.000,00", "Le enviaste a Ana***** Mar***** en su cuenta de Nequi S.A. CF.")!!
        assertEquals(1_000_000L, p.amountCents)
        assertEquals(TxType.EXPENSE, p.type)
        assertEquals("Envío a Nequi", p.counterparty)
        assertEquals("Transferencias", p.category)
    }

    @Test fun nequiReceivedBreB() {
        val p = NotificationParser.parse("Te enviaron plata por Bre-B", "Te enviaron \$10.000. Entra a tu app y revisa tu saldo.")!!
        assertEquals(TxType.INCOME, p.type)
        assertEquals("Te enviaron plata", p.counterparty)
        assertEquals("Transferencias", p.category)
    }

    @Test fun nequiSentOk() {
        val p = NotificationParser.parse("Envío de plata exitoso", "Te contamos que el envío de plata por \$10.000 fue exitoso. Puedes revisar en tus movimientos el detalle del envío.")!!
        assertEquals(TxType.EXPENSE, p.type)
        assertEquals(1_000_000L, p.amountCents)
        assertEquals("Envío de plata", p.counterparty)
        assertEquals("Transferencias", p.category)
    }

    @Test fun nuReceivedWithoutDollarSign() {
        val p = NotificationParser.parse("Recibiste 10.652,00 en tu cuenta", "Te llegó dinero de ANA MARIA PEREZ GOMEZ con tu llave.")!!
        assertEquals(1_065_200L, p.amountCents)
        assertEquals(TxType.INCOME, p.type)
        assertEquals("ANA MARIA PEREZ GOMEZ", p.counterparty)
        assertEquals("Transferencias", p.category)
    }

    @Test fun bareNumbersThatAreNotMoneyAreIgnored() {
        // horas, fechas y últimos dígitos de tarjeta no son montos
        assertEquals(false, NotificationParser.containsAmount("Tu cita es el 11/12/2026 a las 10:30 con la tarjeta *1234"))
    }
}
