package mg.madagestion.domain.license

import java.io.File
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.time.LocalDate
import mg.madagestion.core.BusinessException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LicenseTest {
    @get:Rule val tmp = TemporaryFolder()

    private val pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
    private val pub: PublicKey = pair.public
    private val priv: PrivateKey = pair.private
    private var day: LocalDate = LocalDate.of(2026, 12, 10)

    private fun issue(
        expires: LocalDate?, machine: String? = null, nif: String? = null,
        issued: LocalDate = LocalDate.of(2026, 12, 1), key: PrivateKey = priv
    ): String {
        val (type, code) = when {
            machine != null -> BindType.MACHINE to machine
            nif != null -> BindType.COMPANY to LicenseCodec.companyCodeFor(nif)!!
            else -> BindType.ANY to null
        }
        val payload = LicenseCodec.encodePayload(LicenseCodec.PLAN_PRO, expires, issued, type, code)
        val sig = Signature.getInstance("Ed25519").run { initSign(key); update(LicenseCodec.signedMessage(payload)); sign() }
        return LicenseCodec.format(payload, sig)
    }

    private fun service(dir: File = tmp.newFolder(), id: String = "PC-A") = LicenseService(dir, id, pub) { day }
    private val codeA = LicenseCodec.machineCodeFor("PC-A")
    private val codeB = LicenseCodec.machineCodeFor("PC-B")

    // ---------- Format ----------

    @Test fun base32RoundTrip() {
        val data = ByteArray(80) { (it * 7 + 3).toByte() }
        val text = LicenseCodec.base32Encode(data)
        assertEquals(128, text.length)
        assertTrue(data.contentEquals(LicenseCodec.base32Decode(text)!!))
    }

    @Test fun machineCodeIsStableAndShaped() {
        assertEquals(codeA, LicenseCodec.machineCodeFor("PC-A"))
        assertTrue(codeA != codeB)
        assertTrue(Regex("[A-Z2-7]{4}(-[A-Z2-7]{4}){3}").matches(codeA))
    }

    @Test fun keyParsesWithAllFields() {
        val exp = LocalDate.of(2027, 12, 10)
        val key = issue(exp, codeA)
        val ok = LicenseCodec.parse(key, pub) as LicenseParse.Ok
        assertEquals(exp, ok.data.expires)
        assertEquals(LocalDate.of(2026, 12, 1), ok.data.issued)
        assertEquals(LicenseCodec.PLAN_PRO, ok.data.plan)
        assertEquals(BindType.MACHINE, ok.data.bindType)
        assertEquals(LicenseCodec.normalize(codeA), LicenseCodec.normalize(ok.data.bindCode!!))
    }

    @Test fun lifetimeAndUnboundKeys() {
        val ok = LicenseCodec.parse(issue(null, null), pub) as LicenseParse.Ok
        assertNull(ok.data.expires)
        assertNull(ok.data.bindCode)
        assertEquals(BindType.ANY, ok.data.bindType)
    }

    @Test fun companyKeyCarriesTheNifFingerprint() {
        val ok = LicenseCodec.parse(issue(null, nif = "123 456-789"), pub) as LicenseParse.Ok
        assertEquals(BindType.COMPANY, ok.data.bindType)
        assertEquals(LicenseCodec.companyCodeFor("123456789"), ok.data.bindCode)
    }

    @Test fun nifIsComparedWithoutFormatting() {
        assertEquals(LicenseCodec.companyCodeFor("A-12 3."), LicenseCodec.companyCodeFor("a123"))
        assertNull(LicenseCodec.companyCodeFor("  - . "))
        assertTrue(LicenseCodec.companyCodeFor("123456789") != LicenseCodec.companyCodeFor("123456780"))
    }

    @Test fun bindingTypeCannotBeEditedWithoutBreakingTheSignature() {
        val key = issue(null, nif = "123456789")
        val raw = LicenseCodec.base32Decode(LicenseCodec.normalize(key))!!
        raw[1] = LicenseCodec.PLAN_PRO.toByte()          // type « entreprise » ramené à « libre »
        val forged = LicenseCodec.group(LicenseCodec.base32Encode(raw), 8)
        assertTrue(LicenseCodec.parse(forged, pub) is LicenseParse.Bad)
    }

    @Test fun typingIsForgiving() {
        val key = issue(LocalDate.of(2027, 1, 1), codeA)
        val messy = " " + key.lowercase().replace("-", " \n ") + " "
        assertTrue(LicenseCodec.parse(messy, pub) is LicenseParse.Ok)
    }

    @Test fun editedKeyIsRejected() {
        val key = issue(LocalDate.of(2027, 1, 1), codeA)
        val i = key.indexOf('-') + 3
        val c = key[i]
        val edited = key.substring(0, i) + (if (c == 'A') 'B' else 'A') + key.substring(i + 1)
        assertTrue(LicenseCodec.parse(edited, pub) is LicenseParse.Bad)
        assertTrue(LicenseCodec.parse(key.dropLast(9), pub) is LicenseParse.Bad)
        assertTrue(LicenseCodec.parse("n'importe quoi", pub) is LicenseParse.Bad)
        assertTrue(LicenseCodec.parse("", pub) is LicenseParse.Bad)
    }

    @Test fun keyFromAnotherIssuerIsRejected() {
        val other = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        val forged = issue(null, null, key = other.private)
        assertTrue(LicenseCodec.parse(forged, pub) is LicenseParse.Bad)
    }

    @Test fun cannotExtendExpiryByEditingPayload() {
        // On remplace l'expiration dans la charge utile sans pouvoir refaire la signature.
        val key = issue(LocalDate.of(2027, 1, 1), codeA)
        val raw = LicenseCodec.base32Decode(LicenseCodec.normalize(key))!!
        raw[2] = 0x7F; raw[3] = 0x00
        val forged = LicenseCodec.group(LicenseCodec.base32Encode(raw), 8)
        assertTrue(LicenseCodec.parse(forged, pub) is LicenseParse.Bad)
    }

    @Test fun publicKeyBase64RoundTrip() {
        val b64 = java.util.Base64.getEncoder().encodeToString(pub.encoded)
        assertNotNull(LicenseCodec.publicKeyFromBase64(b64))
        assertNull(LicenseCodec.publicKeyFromBase64(""))
        assertNull(LicenseCodec.publicKeyFromBase64("pas-une-cle"))
    }

    // ---------- Calcul de l'état ----------

    private fun d(y: Int, m: Int, dd: Int) = LocalDate.of(y, m, dd)

    @Test fun trialBoundaries() {
        val start = d(2026, 12, 10)
        assertEquals(30L, (LicenseEvaluator.evaluate(start, null, start) as LicenseStatus.Trial).daysLeft)
        assertEquals(1L, (LicenseEvaluator.evaluate(start.plusDays(29), null, start) as LicenseStatus.Trial).daysLeft)
        assertTrue(LicenseEvaluator.evaluate(start.plusDays(30), null, start) is LicenseStatus.TrialEnded)
        assertFalse(LicenseEvaluator.evaluate(start.plusDays(30), null, start).canWrite)
    }

    @Test fun licenseExpiryAndGrace() {
        val data = LicenseData(1, d(2027, 1, 31), d(2026, 1, 31), BindType.ANY, null)
        val start = d(2026, 1, 1)
        assertTrue(LicenseEvaluator.evaluate(d(2027, 1, 31), data, start) is LicenseStatus.Licensed)
        val g1 = LicenseEvaluator.evaluate(d(2027, 2, 1), data, start) as LicenseStatus.Grace
        assertEquals(14L, g1.daysLeft)
        assertTrue(LicenseEvaluator.evaluate(d(2027, 2, 15), data, start) is LicenseStatus.Grace)
        assertTrue(LicenseEvaluator.evaluate(d(2027, 2, 16), data, start) is LicenseStatus.Expired)
        assertFalse(LicenseEvaluator.evaluate(d(2027, 2, 16), data, start).canWrite)
        val life = LicenseData(1, null, d(2026, 1, 31), BindType.ANY, null)
        assertTrue(LicenseEvaluator.evaluate(d(2040, 1, 1), life, start) is LicenseStatus.Licensed)
    }

    // ---------- Service ----------

    @Test fun freshInstallStartsTrialAndSurvivesRestart() {
        val dir = tmp.newFolder()
        assertEquals(30L, (service(dir).status as LicenseStatus.Trial).daysLeft)
        day = day.plusDays(10)
        assertEquals(20L, (service(dir).status as LicenseStatus.Trial).daysLeft)
    }

    @Test fun trialEndsAndBlocksWrites() {
        val dir = tmp.newFolder()
        val s = service(dir)
        s.checkWritable()
        day = day.plusDays(30)
        try { s.checkWritable(); fail("doit refuser") } catch (e: BusinessException) {
            assertTrue(e.message!!.contains("lecture seule"))
        }
    }

    @Test fun activationUnlocksAndPersists() {
        val dir = tmp.newFolder()
        day = day.plusDays(60)
        val s = service(dir)
        // Premier lancement ce jour-là : l'essai démarre aujourd'hui, on le termine
        day = day.plusDays(31)
        assertFalse(s.also { it.refresh() }.status.canWrite)
        val r = s.activate(issue(day.plusDays(365), codeA))
        assertTrue(r is ActivationResult.Success)
        assertTrue(s.status is LicenseStatus.Licensed)
        s.checkWritable()
        // Après un redémarrage, la clé est relue
        assertTrue(service(dir).status is LicenseStatus.Licensed)
    }

    @Test fun keyForAnotherComputerIsRefused() {
        val s = service()
        val r = s.activate(issue(null, codeB))
        assertTrue(r is ActivationResult.Failure)
        assertTrue((r as ActivationResult.Failure).message.contains("autre ordinateur"))
        assertTrue(s.status is LicenseStatus.Trial)
    }

    @Test fun unboundKeyWorksAnywhere() {
        assertTrue(service(id = "PC-A").activate(issue(null, null)) is ActivationResult.Success)
        assertTrue(service(id = "PC-B").activate(issue(null, null)) is ActivationResult.Success)
    }

    @Test fun expiredKeyIsRefusedButGraceKeyIsAccepted() {
        val s = service()
        val tooOld = s.activate(issue(day.minusDays(16), codeA))
        assertTrue(tooOld is ActivationResult.Failure)
        val inGrace = s.activate(issue(day.minusDays(3), codeA))
        assertTrue(inGrace is ActivationResult.Success)
        assertTrue(s.status is LicenseStatus.Grace)
    }

    @Test fun shorterKeyDoesNotReplaceLongerOne() {
        val s = service()
        assertTrue(s.activate(issue(day.plusDays(400), codeA)) is ActivationResult.Success)
        val r = s.activate(issue(day.plusDays(30), codeA))
        assertTrue(r is ActivationResult.Failure)
        assertEquals(day.plusDays(400), (s.status as LicenseStatus.Licensed).expires)
        // Un renouvellement plus long est accepté
        assertTrue(s.activate(issue(day.plusDays(800), codeA)) is ActivationResult.Success)
        // La licence à vie remplace une clé datée, jamais l'inverse
        assertTrue(s.activate(issue(null, codeA)) is ActivationResult.Success)
        assertTrue(s.activate(issue(day.plusDays(900), codeA)) is ActivationResult.Failure)
    }

    @Test fun editingTrialFileEndsTheTrial() {
        val dir = tmp.newFolder()
        service(dir)
        val f = File(dir, "trial.dat")
        f.writeText(f.readText().replace(Regex("start=.*"), "start=2030-01-01"))
        assertTrue(service(dir).status is LicenseStatus.TrialEnded)
    }

    @Test fun clockRollbackDoesNotRestoreTrialDays() {
        val dir = tmp.newFolder()
        service(dir)
        day = day.plusDays(29)
        assertEquals(1L, (service(dir).status as LicenseStatus.Trial).daysLeft)
        day = day.minusDays(20)               // l'utilisateur recule l'horloge
        assertEquals(1L, (service(dir).status as LicenseStatus.Trial).daysLeft)
        day = day.plusDays(21)                // retour au présent + 1 jour
        assertTrue(service(dir).status is LicenseStatus.TrialEnded)
    }

    @Test fun trialFileCopiedFromAnotherComputerIsNotAccepted() {
        val dir = tmp.newFolder()
        service(dir, "PC-A")
        assertTrue(service(dir, "PC-B").status is LicenseStatus.TrialEnded)
    }

    // ---------- Clé liée au NIF ----------

    @Test fun companyKeyActivatesForTheRightNifWhateverTheFormatting() {
        val dir = tmp.newFolder()
        val s = service(dir)
        s.setCompanyNif("123 456-789")
        assertTrue(s.activate(issue(day.plusDays(365), nif = "123456789")) is ActivationResult.Success)
        assertTrue(s.status is LicenseStatus.Licensed)
        // Redémarrage : la clé est relue, puis revérifiée dès que l'entreprise est chargée
        val again = service(dir)
        again.setCompanyNif("123456789")
        assertTrue(again.status is LicenseStatus.Licensed)
    }

    @Test fun companyKeyIsRefusedForAnotherCompany() {
        val s = service()
        s.setCompanyNif("999888777")
        val r = s.activate(issue(null, nif = "123456789"))
        assertTrue(r is ActivationResult.Failure)
        assertTrue((r as ActivationResult.Failure).message.contains("autre entreprise"))
        assertTrue(s.status is LicenseStatus.Trial)
    }

    @Test fun companyKeyNeedsAFilledNif() {
        val s = service()
        s.setCompanyNif("")
        val r = s.activate(issue(null, nif = "123456789")) as ActivationResult.Failure
        assertTrue(r.message.contains("Renseignez le NIF"))
    }

    @Test fun changingTheNifAfterActivationDropsTheLicenseUntilItMatchesAgain() {
        val s = service()
        s.setCompanyNif("123456789")
        assertTrue(s.activate(issue(null, nif = "123456789")) is ActivationResult.Success)
        s.setCompanyNif("555555555")
        assertTrue(s.status is LicenseStatus.Trial)
        assertTrue(s.storedKeyProblem!!.contains("autre entreprise"))
        s.setCompanyNif("123456789")
        assertTrue(s.status is LicenseStatus.Licensed)
        assertNull(s.storedKeyProblem)
    }

    @Test fun companyKeyIsHeldValidUntilTheCompanyIsLoaded() {
        val dir = tmp.newFolder()
        service(dir).also { it.setCompanyNif("123456789"); it.activate(issue(null, nif = "123456789")) }
        val s = service(dir)                  // base pas encore ouverte : NIF inconnu
        assertTrue(s.status is LicenseStatus.Licensed)
        s.setCompanyNif("000000001")          // l'entreprise chargée a un autre NIF
        assertTrue(s.status is LicenseStatus.Trial)
    }

    @Test fun machineKeyIgnoresTheCompany() {
        val s = service()
        s.setCompanyNif("anything")
        assertTrue(s.activate(issue(null, machine = codeA)) is ActivationResult.Success)
        s.setCompanyNif("other")
        assertTrue(s.status is LicenseStatus.Licensed)
    }

    @Test fun serviceWithoutPublicKeyStillRunsTrialButCannotActivate() {
        val s = LicenseService(tmp.newFolder(), "PC-A", null) { day }
        assertFalse(s.configured)
        assertTrue(s.status is LicenseStatus.Trial)
        assertTrue(s.activate("AAAA") is ActivationResult.Failure)
    }
}
