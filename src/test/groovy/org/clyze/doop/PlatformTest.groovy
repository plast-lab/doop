package org.clyze.doop

import org.clyze.analysis.Analysis
import org.clyze.input.PlatformManager
import spock.lang.Requires
import spock.lang.Specification
import spock.lang.Unroll
import static org.clyze.doop.TestUtils.*

/**
 * Test that all platforms can be selected without crashing Doop.
 */
class PlatformTest extends Specification {

    // @spock.lang.Ignore
    @Unroll
    @Requires(value = { PlatformTest.platformInstalled(data.platform) }, reason = "platform files not installed")
    def "Platform test [#platform]"(String platform) {
        when:
        Main.main2((String[])["-i", Artifacts.HELLO_JAR,
                             "-a", "context-insensitive",
                             "--id", "dry-run-${platform}",
                             "--platform", platform,
                             "--facts-only"])
        Analysis analysis = Main.analysis

        then:
        metaExists(analysis)

        where:
        platform << PlatformManager.ARTIFACTS_FOR_PLATFORM.keySet().findAll { !(it.contains("python")) }
    }

    /** Whether every file of the platform is under DOOP_PLATFORMS_LIB (a platform that is not resolves to a download URL). */
    static boolean platformInstalled(String platform) {
        String lib = System.getenv("DOOP_PLATFORMS_LIB")
        if (!lib)
            return false
        try {
            return PlatformManager.allPlatformFilesExist(new PlatformManager(lib).find(platform))
        } catch (Exception ignored) {
            return false
        }
    }

}
