package com.dyc.ooc.controller;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.dyc.ooc.config.AlipayConfig;
import com.dyc.ooc.domain.pojo.TOrder;
import com.dyc.ooc.domain.vo.AlipayTradeVO;
import com.dyc.ooc.domain.vo.PaySyncVO;
import com.dyc.ooc.service.AlipayService;
import com.dyc.ooc.service.TOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 支付接口（支付宝沙箱）
 * <p>
 * 三个接口构成「双轨制」：<b>异步通知</b>（生产环境主力，公网可达时才能收到）+ <b>主动查询</b>
 * （本地开发主力，因为支付宝打不进 localhost）。两条路径最终都收敛到
 * {@link TOrderService#markPaidByAlipay} 这一个落库入口，保证行为完全一致。
 *
 * @see AlipayService
 */
@RestController
@Slf4j
@RequestMapping("/api/v1/pay")
@Tag(name = "支付管理", description = "支付宝沙箱：发起支付、异步通知回调、主动查询兜底")
public class PaymentController {

    /** 支付宝三要素缺失时的统一提示，避免每个接口各写一句 */
    private static final String MSG_NOT_CONFIGURED =
            "支付宝未配置：请在后端配置 ALIPAY_APP_ID / ALIPAY_PRIVATE_KEY / ALIPAY_PUBLIC_KEY";

    @Autowired
    private AlipayService alipayService;

    @Autowired
    private TOrderService tOrderService;

    @Autowired
    private AlipayConfig alipayConfig;

    // ==================================================================
    //  1. 发起支付
    // ==================================================================

    /**
     * 发起支付宝支付，返回收银台表单 HTML
     * <p>
     * 前端拿到这段 HTML 后要注入 DOM 并<b>手动</b> {@code form.submit()}（整页跳到支付宝）。
     * 注意浏览器不执行 {@code innerHTML} 注入进来的 {@code <script>}，
     * 表单里自带的自动提交脚本在 SPA 里不会自己跑。
     *
     * @param orderId 订单ID
     * @return 成功：{@code data} 为收银台表单 HTML 字符串；失败：业务错误信息
     */
    @PostMapping("/alipay/{orderId}")
    @Operation(summary = "发起支付宝支付", description = "返回收银台表单 HTML，前端注入后 submit 即整页跳转")
    public SaResult createPay(@PathVariable Long orderId) {
        if (!alipayService.isConfigured()) {
            return SaResult.error(MSG_NOT_CONFIGURED);
        }

        Long userId = StpUtil.getLoginIdAsLong();
        try {
            // 归属校验：不加这一步，任何登录用户拿别人的 orderId 就能拉起支付
            TOrder order = tOrderService.validateOrderOwnership(orderId, userId);

            if (order.getStatus() != 0) {
                // 已支付 / 制作中 / 已取餐 / 已取消，都不该再进收银台
                return SaResult.error("该订单不是待支付状态，无法发起支付");
            }

            // ===== 重复点击支付的前置检查 =====
            // 用户可能已经付过，但上一次的回调丢了、主动查询也没跑到，本地还停在「待支付」。
            // 这时直接把他丢进收银台，支付宝会返回 ACQ.TRADE_HAS_SUCCESS，
            // 用户看到一句看不懂的报错，其实他已经付完了。
            // 所以先问一次支付宝：真付过了就直接落库，告诉他"已支付"。
            //
            // 反过来，如果支付宝侧只是一笔未付款交易（WAIT_BUYER_PAY），这里什么都不用做——
            // 同一 out_trade_no + 同参数的重复请求本来就是幂等的，直接复用即可。
            // 绝不能"先关单再重建"：一关单 out_trade_no 就作废，用户再也付不了这一单。
            AlipayTradeVO trade = alipayService.queryTrade(order.getOrderNo());
            if (trade.isPaid()) {
                tOrderService.markPaidByAlipay(order.getId(), trade.getTradeNo(), trade.getTotalAmount());
                log.info("[Pay] 订单实际已支付，已补齐落库 orderNo={} tradeNo={}", order.getOrderNo(), trade.getTradeNo());
                return SaResult.error("该订单已支付成功，无需重复支付");
            }

            String formHtml = alipayService.createPagePay(order);
            log.info("[Pay] 生成收银台表单 orderNo={} 金额={}", order.getOrderNo(), order.getTotalAmount());
            return SaResult.data(formHtml);
        } catch (RuntimeException e) {
            log.warn("[Pay] 发起支付失败 orderId={} 原因={}", orderId, e.getMessage());
            return SaResult.error(e.getMessage());
        }
    }

    // ==================================================================
    //  2. 异步通知（支付宝 → 我们）
    // ==================================================================

    /**
     * 支付宝异步通知回调
     * <p>
     * <b>本方法必须返回纯文本 {@code success} / {@code failure}，绝不能走 SaResult 的 JSON 包装</b>——
     * 支付宝只认 {@code success} 这个字符串，收到任何别的东西都视为"商户没处理成功"，
     * 然后按 4m/10m/20m/… 的节奏<b>重试 25 小时</b>。
     * <p>
     * 路径 {@code /alipay/notify} 与 {@code /alipay/{orderId}} 形似，但 Spring MVC 按
     * <b>具体性（specificity）</b>排序匹配，字面量段优先于路径变量，所以不会被
     * {@code {orderId}} 抢走（也不会去尝试把 "notify" 转成 Long 而报 400）。
     * <p>
     * <b>本接口在 SaTokenConfig 里放行</b>——支付宝没有登录态，不放行会被 401 挡掉。
     * <p>
     * <b>验证边界</b>：本机 localhost 收不到支付宝的回调（无公网地址），
     * 本地唯一能验证的是负向用例（构造错误签名请求 → 验签拒绝）。正向路径要在有公网的环境才能跑通。
     *
     * @return 纯文本 {@code success} 或 {@code failure}
     */
    @PostMapping("/alipay/notify")
    @Operation(summary = "支付宝异步通知", description = "验签 + app_id 校验 + 幂等落库，返回纯文本 success/failure")
    public String alipayNotify(HttpServletRequest request) {
        Map<String, String> params = extractParams(request);
        String outTradeNo = params.get("out_trade_no");
        String tradeStatus = params.get("trade_status");

        try {
            // ===== 1. 验签：确认这条通知确实来自支付宝、且中途没被改过 =====
            if (!alipayService.verifyNotify(params)) {
                log.warn("[PayNotify] 验签不通过，已拒绝 outTradeNo={}", outTradeNo);
                return "failure";
            }

            // ===== 2. app_id 校验：确认这条通知是发给"我们"的 =====
            // 验签用的是支付宝公钥，全平台通用——别人家应用的合法通知也能通过验签。
            // 不比对 app_id 的话，另一个应用的支付结果能改到我们的订单上。
            if (!alipayConfig.getAppId().equals(params.get("app_id"))) {
                log.warn("[PayNotify] app_id 不匹配，已拒绝 通知app_id={} 本应用appId={}",
                        params.get("app_id"), alipayConfig.getAppId());
                return "failure";
            }

            // ===== 3. 只处理支付成功的两种终态 =====
            // WAIT_BUYER_PAY（等待付款）、TRADE_CLOSED（已关闭）等状态不需要改单。
            // 但仍然要回 success —— 否则支付宝会一直重推一个我们本来就不打算处理的状态。
            if (!AlipayTradeVO.STATUS_SUCCESS.equals(tradeStatus)
                    && !AlipayTradeVO.STATUS_FINISHED.equals(tradeStatus)) {
                log.info("[PayNotify] 非支付成功状态，无需处理 outTradeNo={} tradeStatus={}", outTradeNo, tradeStatus);
                return "success";
            }

            // ===== 4. 落库 =====
            // 通知里只有 out_trade_no（= 我们的 order_no），拿不到自增主键，所以先按订单号查
            TOrder order = tOrderService.getByOrderNo(outTradeNo);
            if (order == null) {
                log.error("[PayNotify] 本地查不到订单，无法落库 outTradeNo={} tradeNo={}",
                        outTradeNo, params.get("trade_no"));
                return "failure";
            }

            // 金额校验、幂等、改状态、推管理员都在这个方法里，与主动查询路径共用
            boolean changed = tOrderService.markPaidByAlipay(
                    order.getId(), params.get("trade_no"), params.get("total_amount"));
            log.info("[PayNotify] 处理完成 outTradeNo={} tradeNo={} 本次是否落库={}",
                    outTradeNo, params.get("trade_no"), changed);
            return "success";
        } catch (Exception e) {
            // 任何异常都回 failure，让支付宝重试，给我们修复的机会。
            // 回 success 等于"假装处理成功"，这笔支付就永久丢了——宁可吵一点，也不能丢账。
            log.error("[PayNotify] 处理异步通知异常 outTradeNo={}", outTradeNo, e);
            return "failure";
        }
    }

    // ==================================================================
    //  3. 主动查询兜底
    // ==================================================================

    /**
     * 主动查询支付结果（回跳页调用）
     * <p>
     * 用户在支付宝收银台付完款后，浏览器会被 302 回 {@code return_url}（即回跳页），
     * 回跳页调用本接口，后端反向用 {@code alipay.trade.query} 查真实状态并落库。
     * <p>
     * 这是本地开发环境下的主力路径（支付宝打不进 localhost）；
     * 部署到有公网的环境后异步通知自动生效，本接口退化为一道冗余保险，<b>代码零改动</b>。
     *
     * @param orderId 订单ID
     * @return {@link PaySyncVO}
     */
    @PostMapping("/alipay/{orderId}/sync")
    @Operation(summary = "主动查询支付结果", description = "回跳页调用，反向查询支付宝真实交易状态并同步到本地订单")
    public SaResult syncPayResult(@PathVariable Long orderId) {
        if (!alipayService.isConfigured()) {
            return SaResult.error(MSG_NOT_CONFIGURED);
        }

        Long userId = StpUtil.getLoginIdAsLong();
        try {
            TOrder order = tOrderService.validateOrderOwnership(orderId, userId);

            // 本地已经不是「待支付」了，就不用再问支付宝——既省一次网络往返，也避免重复处理
            if (order.getStatus() != 0) {
                return SaResult.data(buildSyncVO(order));
            }

            AlipayTradeVO trade = alipayService.queryTrade(order.getOrderNo());
            if (trade.isPaid()) {
                // 返回 false 只代表"异步通知抢先落库了"，对调用方来说结果同样是已支付，
                // 所以不看返回值，统一以重新查库的结果为准
                tOrderService.markPaidByAlipay(order.getId(), trade.getTradeNo(), trade.getTotalAmount());
            } else {
                log.info("[PaySync] 支付宝侧尚未支付 orderNo={} exists={} status={}",
                        order.getOrderNo(), trade.isExists(), trade.getStatus());
            }

            TOrder latest = tOrderService.getById(orderId);
            return SaResult.data(buildSyncVO(latest));
        } catch (RuntimeException e) {
            log.warn("[PaySync] 查询支付结果失败 orderId={} 原因={}", orderId, e.getMessage());
            return SaResult.error(e.getMessage());
        }
    }

    // ==================================================================
    //  内部工具
    // ==================================================================

    /**
     * 把支付宝回传的表单参数拆成 Map
     * <p>
     * <b>不能声明成 {@code @RequestBody} 对象</b>：一是支付宝发的是
     * {@code application/x-www-form-urlencoded} 而不是 JSON；二是验签必须用支付宝
     * <b>原始的参数集</b>，经过任何对象转换（多字段/少字段/字段名对不上）都会导致验签失败。
     * <p>
     * 取值依赖 Spring Boot 默认的 {@code server.servlet.encoding.charset=UTF-8}
     * 且请求编码强制生效——通知里的 {@code subject}（如"校园点餐 取餐号 A012"）含中文，
     * 解码字符集和 {@code alipay.charset} 必须一致，否则这一类参数会验签失败。
     */
    private Map<String, String> extractParams(HttpServletRequest request) {
        Map<String, String> params = new HashMap<>();
        for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
            String[] values = entry.getValue();
            params.put(entry.getKey(), (values != null && values.length > 0) ? values[0] : "");
        }
        return params;
    }

    /** 由本地订单状态推导同步结果（已支付 = 待制作 / 制作完成 / 已取餐） */
    private PaySyncVO buildSyncVO(TOrder order) {
        PaySyncVO vo = new PaySyncVO();
        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setPaid(order.getStatus() != 0 && order.getStatus() != 4);
        vo.setOrderStatus(order.getStatus());
        return vo;
    }
}