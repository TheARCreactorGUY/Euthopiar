package com.euthopiar.ui.home

import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.core.gifts.EntitlementSnapshot
import com.euthopiar.core.gifts.GiftCategory
import com.euthopiar.core.gifts.GiftGrantRecord
import com.euthopiar.core.gifts.GiftStatus
import com.euthopiar.core.gifts.UnlockedCosmeticItem
import com.euthopiar.data.common.DonationConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDonationReminderTest {

    @Test
    fun freeGoodwillOrCommunityCosmeticDoesNotSuppressDonationReminder() {
        val entitlements = EntitlementSnapshot(
            cosmeticsBySlot = mapOf(
                CosmeticSlot.AVATAR_PRESET to listOf(
                    UnlockedCosmeticItem(
                        slot = CosmeticSlot.AVATAR_PRESET,
                        key = "pixel.welcome",
                        label = "Welcome",
                        grantCategory = GiftCategory.GOODWILL
                    )
                )
            )
        )
        val freeGrants = listOf(
            GiftGrantRecord(
                id = "g1",
                giftCategory = GiftCategory.GOODWILL.wireName,
                status = GiftStatus.ACTIVE.wireName
            ),
            GiftGrantRecord(
                id = "g2",
                giftCategory = GiftCategory.COMMUNITY.wireName,
                status = GiftStatus.ACTIVE.wireName
            )
        )

        assertTrue(entitlements.hasAnyCosmetics)
        assertFalse(isActiveSupporterForDonationReminder(entitlements, freeGrants))
    }

    @Test
    fun activeSupporterOrAllAccessSuppressesDonationReminder() {
        val activeSupporterGrant = GiftGrantRecord(
            id = "s1",
            giftCategory = GiftCategory.SUPPORTER.wireName,
            status = GiftStatus.ACTIVE.wireName
        )
        val revokedSupporterGrant = GiftGrantRecord(
            id = "s2",
            giftCategory = GiftCategory.SUPPORTER.wireName,
            status = GiftStatus.REVOKED.wireName
        )
        val allCosmeticsPass = EntitlementSnapshot(
            unlockedFeatures = setOf(EntitlementSnapshot.ALL_COSMETICS_ACCESS_FEATURE)
        )
        val creatorPass = EntitlementSnapshot(
            unlockedFeatures = setOf(EntitlementSnapshot.CREATOR_ALL_ACCESS_FEATURE)
        )

        assertTrue(isActiveSupporterForDonationReminder(EntitlementSnapshot.EMPTY, listOf(activeSupporterGrant)))
        assertFalse(isActiveSupporterForDonationReminder(EntitlementSnapshot.EMPTY, listOf(revokedSupporterGrant)))
        assertTrue(isActiveSupporterForDonationReminder(allCosmeticsPass, emptyList()))
        assertTrue(isActiveSupporterForDonationReminder(creatorPass, emptyList()))
    }

    @Test
    fun donationReminderTriggerConditionsWorkAsExpected() {
        val now = 1_700_000_000_000L
        assertTrue(shouldShowDonationReminder(0L, "", "1.9.8", now))
        assertTrue(shouldShowDonationReminder(now - 60_000L, "1.9.7", "1.9.8", now))
        assertTrue(shouldShowDonationReminder(now - DonationConfig.COOLDOWN_MS, "1.9.8", "1.9.8", now))
        assertTrue(shouldShowDonationReminder(now + 60_000L, "1.9.8", "1.9.8", now))
        assertFalse(shouldShowDonationReminder(now - (DonationConfig.COOLDOWN_MS - 1_000L), "1.9.8", "1.9.8", now))
    }
}
