package mg.madagestion.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionsTest {
    @Test fun newerPatch() = assertTrue(Versions.isNewer("desktop-v1.9.2", "1.9.1"))
    @Test fun sameVersion() = assertFalse(Versions.isNewer("v1.9.1", "1.9.1"))
    @Test fun olderVersion() = assertFalse(Versions.isNewer("1.8.9", "1.9.1"))
    @Test fun numericNotTextual() = assertTrue(Versions.isNewer("1.10.0", "1.9.0"))
    @Test fun differentLengths() { assertTrue(Versions.isNewer("2.0.1", "2.0")); assertFalse(Versions.isNewer("2.0", "2.0.0")) }
    @Test fun extractFromTag() { assertEquals("1.9.2", Versions.extract("desktop-v1.9.2")); assertNull(Versions.extract("latest")) }
}
