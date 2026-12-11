package mg.madagestion.domain.license

import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Garde-fou : sans clé publique, une version publiée ne pourrait activer aucune clé produit.
 * Si ce test échoue, exécutez `java tools/KeyGen.java init` et collez la clé publique dans LicensePublicKey.kt (voir LICENCES.md).
 */
class LicenseConfigTest {
    @Test fun publicKeyIsConfigured() {
        assertNotNull(
            "Clé publique de licence absente ou illisible : voir LICENCES.md (java tools/KeyGen.java init).",
            LicenseCodec.publicKeyFromBase64(LICENSE_PUBLIC_KEY_B64)
        )
    }
}
