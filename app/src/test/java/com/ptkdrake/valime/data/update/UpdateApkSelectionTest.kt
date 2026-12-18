package com.ptkdrake.valime.data.update

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateApkSelectionTest {
    private val assets = listOf(
        "Valime-armeabi-v7a.apk",
        "Valime.apk",
        "Valime-arm64-v8a.apk",
    )

    /** Releases published before v0.1.34 used all-lowercase asset names. */
    private val legacyAssets = listOf(
        "valime-armeabi-v7a.apk",
        "valime.apk",
        "valime-arm64-v8a.apk",
    )

    @Test
    fun arm64DeviceGetsArm64Split() {
        assertEquals(
            "Valime-arm64-v8a.apk",
            preferredReleaseApkName(assets, listOf("arm64-v8a", "armeabi-v7a")),
        )
    }

    @Test
    fun armV7DeviceGetsArmV7Split() {
        assertEquals(
            "Valime-armeabi-v7a.apk",
            preferredReleaseApkName(assets, listOf("armeabi-v7a")),
        )
    }

    @Test
    fun unknownAbiFallsBackToUniversal() {
        assertEquals("Valime.apk", preferredReleaseApkName(assets, listOf("x86_64")))
    }

    /** Asset names since the underscore rename that keeps Valime.apk first alphabetically. */
    private val underscoreAssets = listOf(
        "Valime.apk",
        "Valime_arm64-v8a.apk",
        "Valime_armeabi-v7a.apk",
    )

    @Test
    fun underscoreNamedSplitsResolvePerAbi() {
        assertEquals(
            "Valime_arm64-v8a.apk",
            preferredReleaseApkName(underscoreAssets, listOf("arm64-v8a", "armeabi-v7a")),
        )
        assertEquals(
            "Valime_armeabi-v7a.apk",
            preferredReleaseApkName(underscoreAssets, listOf("armeabi-v7a")),
        )
        assertEquals("Valime.apk", preferredReleaseApkName(underscoreAssets, listOf("x86_64")))
    }

    @Test
    fun legacyLowercaseAssetsStillResolve() {
        assertEquals(
            "valime-arm64-v8a.apk",
            preferredReleaseApkName(legacyAssets, listOf("arm64-v8a")),
        )
        assertEquals("valime.apk", preferredReleaseApkName(legacyAssets, listOf("x86_64")))
    }

    /** A release published after the mobile/TV flavor split carries both families. */
    private val splitFormFactorAssets = listOf(
        "Valime.apk",
        "Valime_arm64-v8a.apk",
        "Valime_armeabi-v7a.apk",
        "Valime_tv.apk",
        "Valime_tv_arm64-v8a.apk",
        "Valime_tv_armeabi-v7a.apk",
    )

    @Test
    fun phoneNeverTakesATvAsset() {
        assertEquals(
            "Valime_arm64-v8a.apk",
            preferredReleaseApkName(splitFormFactorAssets, listOf("arm64-v8a"), isTv = false),
        )
        assertEquals(
            "Valime.apk",
            preferredReleaseApkName(splitFormFactorAssets, listOf("x86_64"), isTv = false),
        )
    }

    @Test
    fun tvTakesTheTvAsset() {
        assertEquals(
            "Valime_tv_armeabi-v7a.apk",
            preferredReleaseApkName(splitFormFactorAssets, listOf("armeabi-v7a"), isTv = true),
        )
        assertEquals(
            "Valime_tv.apk",
            preferredReleaseApkName(splitFormFactorAssets, listOf("x86"), isTv = true),
        )
    }

    /** Releases from before the split have no TV family; a TV must still be able to update. */
    @Test
    fun tvFallsBackToTheOnlyFamilyAPreSplitReleaseHas() {
        assertEquals(
            "Valime_arm64-v8a.apk",
            preferredReleaseApkName(underscoreAssets, listOf("arm64-v8a"), isTv = true),
        )
    }

    /** The legacy "first .apk by name" updaters must still land on the universal phone build. */
    @Test
    fun universalPhoneAssetStillSortsFirst() {
        assertEquals("Valime.apk", splitFormFactorAssets.sorted().first())
    }

    @Test
    fun versionComparisonDistinguishesNewerEqualAndOlderReleases() {
        assertEquals(1, compareAppVersions(remote = "0.1.39", installed = "0.1.38"))
        assertEquals(0, compareAppVersions(remote = "0.1.38", installed = "0.1.38"))
        assertEquals(-1, compareAppVersions(remote = "0.1.37", installed = "0.1.38"))
        assertEquals(0, compareAppVersions(remote = "0.1.38.0", installed = "0.1.38"))
        assertEquals(0, compareAppVersions(remote = "v0.1.38", installed = "0.1.38-debug"))
    }
}
