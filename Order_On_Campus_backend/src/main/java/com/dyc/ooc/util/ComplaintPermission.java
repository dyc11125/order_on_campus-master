package com.dyc.ooc.util;

/**
 * 投诉处理权限判定（纯函数，不依赖 SaToken 与数据库，便于单测）。
 * <p>
 * 判定顺序是契约的一部分，不要调换：
 * <ol>
 *   <li>食品安全类投诉只有平台（system_admin）可判定——商户自审的话「放心点餐」不成立；</li>
 *   <li>非平台账号必须管辖该窗口，否则无权处理。</li>
 * </ol>
 * 「已处理」状态校验不属于权限，仍留在 Controller 里，避免返回码优先级发生变化。
 */
public final class ComplaintPermission {

    public enum Deny {
        /** 允许处理 */
        NONE,
        /** 食品安全类仅平台可判定 */
        FOOD_SAFETY_ONLY_PLATFORM,
        /** 非平台账号且无权管辖该窗口 */
        NOT_MANAGED_WINDOW
    }

    private ComplaintPermission() {
    }

    /**
     * @param type          投诉类型（food_safety / quality / timeout / service，可为 null）
     * @param systemAdmin   当前账号是否 system_admin
     * @param managedWindow 当前账号是否管辖该投诉所属窗口（平台账号传 true 即可）
     */
    public static Deny check(String type, boolean systemAdmin, boolean managedWindow) {
        if ("food_safety".equals(type) && !systemAdmin) {
            return Deny.FOOD_SAFETY_ONLY_PLATFORM;
        }
        if (!systemAdmin && !managedWindow) {
            return Deny.NOT_MANAGED_WINDOW;
        }
        return Deny.NONE;
    }
}