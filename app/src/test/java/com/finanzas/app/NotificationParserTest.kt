package com.finanzas.app

import com.finanzas.app.data.Account
import com.finanzas.app.data.AccountKind
import com.finanzas.app.data.MerchantMatcher
import com.finanzas.app.data.Movement
import com.finanzas.app.data.TxType
import com.finanzas.app.notif.NotificationParser
import com.finanzas.app.ui.countUp
import com.finanzas.app.ui.displayTitle
import com.finanzas.app.ui.percentLabel
import com.finanzas.app.ui.savedInCajitas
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
        val p = NotificationParser.parse("Recibiste 12.345,00 en tu cuenta", "Te llegó dinero de ANA MARIA PEREZ GOMEZ con tu llave.")!!
        assertEquals(1_234_500L, p.amountCents)
        assertEquals(TxType.INCOME, p.type)
        assertEquals("ANA MARIA PEREZ GOMEZ", p.counterparty)
        assertEquals("Transferencias", p.category)
    }

    @Test fun bareNumbersThatAreNotMoneyAreIgnored() {
        // horas, fechas y últimos dígitos de tarjeta no son montos
        assertEquals(false, NotificationParser.containsAmount("Tu cita es el 11/12/2026 a las 10:30 con la tarjeta *1234"))
    }

    @Test fun nuCardPurchaseNamesTheStore() {
        val p = NotificationParser.parse("Compra aprobada por \$35.250,90", "Tu compra en TIENDA LUNA por \$35.250,90 con tu tarjeta terminada en 1234 ha sido APROBADA. ")!!
        assertEquals(3_525_090L, p.amountCents)
        assertEquals(TxType.EXPENSE, p.type)
        assertEquals("TIENDA LUNA", p.counterparty)
    }

    @Test fun nuPsePaymentNamesTheCompany() {
        val p = NotificationParser.parse("Nu", "Pago aprobado por \$45.500,50\nPagaste en EMPRESA CELULAR S.A.  con tu cuenta de ahorros. Si tienes dudas contáctanos via chat.")!!
        assertEquals(4_550_050L, p.amountCents)
        assertEquals("EMPRESA CELULAR S.A.", p.counterparty)
    }

    @Test fun pendingPaymentRequestIsNotAnExpense() {
        assertNull(NotificationParser.parse("Tienes un pago por \$45.500,50 de EMPRESA S.A.", "Completa tu pago de forma fácil y segura en tu app Nu."))
    }

    @Test fun nequiAmountWithoutSignOrSeparators() {
        val text = "ANA PEREZ te envió 150000, ¡lo mejor!"
        assertEquals(true, NotificationParser.containsAmount("Envío $text"))
        val p = NotificationParser.parse("Envío", text)!!
        assertEquals(15_000_000L, p.amountCents)
        assertEquals(TxType.INCOME, p.type)
        assertEquals("ANA PEREZ", p.counterparty)
        assertEquals(false, NotificationParser.containsAmount("Ana te envió 3001234567"))
    }

    @Test fun transferToAnotherBankIsNotAPurchase() {
        val f = NotificationParser.parse("Enviaste \$20.000,00", "Le enviaste a Ana***** Mar***** en su cuenta de Banco Falabella S.A..")!!
        assertEquals("Transferencias", f.category)
        assertEquals("Envío a Banco Falabella", f.counterparty)
        assertNull(MerchantMatcher.match(NotificationParser.withoutBankNames("Le enviaste a Ana en su cuenta de Banco Falabella S.A..")))
        val o = NotificationParser.parse("Enviaste \$20.000,00", "Le enviaste a Ana***** Mar***** en su cuenta de PLATA. S.A..")!!
        assertEquals("Envío a Plata", o.counterparty)
    }

    @Test fun animatedAmountEndsExact() {
        assertEquals(1_083_871_002L, countUp(0, 1_083_871_002L, 1f))
    }

    @Test fun oldMovementsShowTheStore() {
        val m = Movement(
            amountCents = 2_000_000, type = TxType.EXPENSE, category = "Compras", description = "Compra aprobada por \$20.000,00", source = "Nu", timestamp = 0,
            rawText = "Compra aprobada por \$20.000,00\nTu compra en TIENDA LUNA por \$20.000,00 con tu tarjeta terminada en 1234 ha sido APROBADA.",
        )
        assertEquals("TIENDA LUNA", displayTitle(m))
        assertEquals("regalo", displayTitle(m.copy(description = "regalo")))
    }

    @Test fun percentages() {
        assertEquals("<1%", percentLabel(4, 1000))
        assertEquals("38%", percentLabel(376, 1000))
        assertEquals("0%", percentLabel(0, 0))
    }

    @Test fun plataDepositAndTransfer() {
        val d = NotificationParser.parse("Depósito", "\$60.000 de Ana a tu Bolsillo")!!
        assertEquals(TxType.INCOME, d.type)
        assertEquals("Ana", d.counterparty)
        assertEquals(0, NotificationParser.pocketIndex("Depósito \$60.000 de Ana a tu Bolsillo", listOf("Bolsillo Meta")))
        assertNull(NotificationParser.pocketIndex("Compraste \$60.000", listOf("Bolsillo Meta")))
        val t = NotificationParser.parse("Transferencia", "\$15.000 a Ana")!!
        assertEquals(TxType.EXPENSE, t.type)
        assertEquals("Ana", t.counterparty)
    }

    @Test fun cajitasCountAsSavings() {
        val accounts = listOf(
            Account(id = 1, name = "Nu"), Account(id = 2, name = "Mío", parentId = 1),
            Account(id = 3, name = "Tarjeta", parentId = 1, kind = AccountKind.CREDIT),
        )
        assertEquals(500L, savedInCajitas(accounts, mapOf(1L to 100L, 2L to 500L, 3L to -300L)))
    }
}
