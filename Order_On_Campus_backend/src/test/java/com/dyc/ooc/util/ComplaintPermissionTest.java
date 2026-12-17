package com.dyc.ooc.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 投诉权限判定单测：锁住「判定顺序」与「空值安全」两个容易在重构中走样的点。
 */
class ComplaintPermissionTest {

    @Test
    void foodSafetyDeniedForMerchant() {
        assertEquals(ComplaintPermission.Deny.FOOD_SAFETY_ONLY_PLATFORM,
                ComplaintPermission.check("food_safety", false, true));
    }

    @Test
    void foodSafetyAllowedForPlatform() {
        assertEquals(ComplaintPermission.Deny.NONE,
                ComplaintPermission.check("food_safety", true, true));
    }

    @Test
    void normalTypeDeniedOutOfScope() {
        assertEquals(ComplaintPermission.Deny.NOT_MANAGED_WINDOW,
                ComplaintPermission.check("quality", false, false));
    }

    @Test
    void normalTypeAllowedInScope() {
        assertEquals(ComplaintPermission.Deny.NONE,
                ComplaintPermission.check("quality", false, true));
    }

    @Test
    void platformNotLimitedByWindow() {
        assertEquals(ComplaintPermission.Deny.NONE,
                ComplaintPermission.check("quality", true, false));
    }

    @Test
    void nullTypeDoesNotThrowAndFallsToScopeCheck() {
        assertEquals(ComplaintPermission.Deny.NOT_MANAGED_WINDOW,
                ComplaintPermission.check(null, false, false));
        assertEquals(ComplaintPermission.Deny.NONE,
                ComplaintPermission.check(null, false, true));
    }
}