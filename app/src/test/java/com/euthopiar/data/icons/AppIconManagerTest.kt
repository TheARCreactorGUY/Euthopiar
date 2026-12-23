package com.euthopiar.data.icons

import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.core.gifts.EntitlementSnapshot
import com.euthopiar.core.gifts.GiftCategory
import com.euthopiar.core.gifts.UnlockedCosmeticItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconManagerTest {

    @Test
    fun catalogHasThreeFreeAndFiveUniquePremiumIcons() {
        assertEquals(8, AppIconManager.allIcons.size)
        assertEquals(3, AppIconManager.freeIcons.size)
        assertEquals(5, AppIconManager.premiumIcons.size)

        assertEquals(8, AppIconManager.allIcons.map { it.id }.toSet().size)
        assertEquals(8, AppIconManager.allIcons.map { it.aliasClassName }.toSet().size)
        assertEquals(8, AppIconManager.allIcons.map { it.assetPath }.toSet().size)
        assertEquals(5, AppIconManager.premiumIcons.mapNotNull { it.cosmeticKey }.toSet().size)
        assertTrue(AppIconManager.freeIcons.all { it.cosmeticKey == null && it.vaultStoragePath == null })
        assertTrue(AppIconManager.premiumIcons.all { it.cosmeticKey?.startsWith("icon:") == true && it.vaultStoragePath?.startsWith("app_icons/euthopiar_icon_") == true })
        assertNotNull(AppIconManager.findByCosmeticKey("icon:rose_crimson"))
    }

    @Test
    fun freeIconsAlwaysUnlockedAndPremiumIconsGatedByEntitlements() {
        val empty = EntitlementSnapshot.EMPTY
        assertTrue(AppIconManager.freeIcons.all { AppIconManager.isUnlocked(it, empty) })
        assertTrue(AppIconManager.premiumIcons.none { AppIconManager.isUnlocked(it, empty) })

        val singleIcon = EntitlementSnapshot.EMPTY.copy(
            cosmeticsBySlot = mapOf(
                CosmeticSlot.APP_ICON to listOf(
                    UnlockedCosmeticItem(
                        slot = CosmeticSlot.APP_ICON,
                        key = "icon:glacier_cyan",
                        label = "Glacier Cyan",
                        sourceTitle = "Supporter Pack",
                        grantCategory = GiftCategory.SUPPORTER,
                    ),
                ),
            ),
        )
        assertTrue(AppIconManager.isUnlocked(AppIconManager.findById("glacier_cyan")!!, singleIcon))
        assertFalse(AppIconManager.isUnlocked(AppIconManager.findById("imperial_gold")!!, singleIcon))
        assertEquals(1, singleIcon.unlockedAppIcons().size)

        val allAccess = EntitlementSnapshot.EMPTY.copy(
            unlockedFeatures = setOf(EntitlementSnapshot.ALL_COSMETICS_ACCESS_FEATURE),
        )
        assertTrue(AppIconManager.premiumIcons.all { AppIconManager.isUnlocked(it, allAccess) })
    }

    @Test
    fun resolveIconIdOrFallbackRevertsLockedOrUnknownToDefault() {
        val empty = EntitlementSnapshot.EMPTY
        assertEquals("arctic_slate", AppIconManager.resolveIconIdOrFallback("arctic_slate", empty))
        assertEquals("midnight_sapphire", AppIconManager.resolveIconIdOrFallback("midnight_sapphire", empty))
        assertEquals(
            AppIconManager.DEFAULT_ICON_ID,
            AppIconManager.resolveIconIdOrFallback("imperial_gold", empty),
        )
        assertEquals(
            AppIconManager.DEFAULT_ICON_ID,
            AppIconManager.resolveIconIdOrFallback("icon:glacier_cyan", empty),
        )
        assertEquals(
            AppIconManager.DEFAULT_ICON_ID,
            AppIconManager.resolveIconIdOrFallback("does_not_exist", empty),
        )
    }

    @Test
    fun findByCosmeticKeyAndBundledDescriptorsMatch() {
        val descriptors = AppIconManager.bundledAppIconDescriptors()
        assertEquals(5, descriptors.size)
        for (descriptor in descriptors) {
            assertEquals(CosmeticSlot.APP_ICON, descriptor.slot)
            val match = AppIconManager.findByCosmeticKey(descriptor.key)
            assertNotNull(match)
            assertEquals(descriptor.label, match?.label)
        }
    }
}
