package com.dyc.ooc.service.impl;

import com.alipay.api.AlipayApiException;
import com.alipay.api.domain.AlipayTradeCloseModel;
import com.alipay.api.domain.AlipayTradePagePayModel;
import com.alipay.api.domain.AlipayTradeQueryModel;
import com.alipay.api.internal.util.AlipaySignature;
import com.alipay.api.request.AlipayTradeCloseRequest;
import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.request.AlipayTradeQueryRequest;
import com.alipay.api.response.AlipayTradeCloseResponse;
import com.alipay.api.response.AlipayTradeQueryResponse;
import com.dyc.ooc.config.AlipayConfig;
import com.dyc.ooc.domain.pojo.TOrder;
import com.dyc.ooc.domain.vo.AlipayTradeVO;
import com.dyc.ooc.service.AlipayService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Date;
import java.util.Map;

/**
 * 支付宝网关适配器实现
 * <p>
 * <b>只依赖 {@link AlipayConfig}，不注入任何业务 Service / Mapper</b>——理由见 {@link AlipayService} 接口注释。
 *
 * @author dyc
 * @see AlipayService
 */
@Slf4j
@Service
public class AlipayServiceImpl implements AlipayService {

    /** 支付宝业务错误码：交易不存在（用户下了单但一次都没点过支付） */
    private static final String SUB_CODE_TRADE_NOT_EXIST = "ACQ.TRADE_NOT_EXIST";

    /** 电脑网站支付的固定产品码，照抄支付宝文档，不是可选项 */
    private static final String PRODUCT_CODE_PAGE_PAY = "FAST_INSTANT_TRADE_PAY";

    /**
     * {@code timeout_express} 的硬上限，单位分钟。
     * <p>
     * <b>900 不是我们挑的，是支付宝沙箱的硬限制</b>：超过就返回 INVALID_PARAMETER，
     * 收银台页面显示「订单信息无法识别，建议联系卖家」。2026-10-24 实测边界正好卡在 900 ——
     * 900m 通过并落到 excashier 收银台，901m 被拒，两次请求其余参数逐字相同。
     * <p>
     * 触发条件是「订单剩余有效期 &gt; 15 小时」，而本方法算的是<b>剩余</b>时间，
     * 所以待支付窗口一旦超过 15h，订单在<b>最早的那几个小时里必然付不了款</b>
     * （窗口 24h 时是下单后头 9 小时）。窗口已在 2026-10-24 收到 15 分钟，
     * 因此下面那段截断现在只作兜底：拦住存量 24h 订单和 {@code payExpireTime} 缺失的异常数据，
     * 不让一个越界的值发到网关上去。
     * <p>
     * <b>截断有代价，不是免费的兜底</b>：截断后支付宝侧会比本地先到期，
     * 交易一旦自动关闭，同一个 {@code out_trade_no} 就作废、不能复用（ACQ.TRADE_HAS_CLOSE），
     * 用户只能重新下单。所以要动这个值，必须同时确认本地窗口 ≤ 它。
     */
    private static final long MAX_TIMEOUT_MINUTES = 900L;

    /** 订单标题前缀（收银台上显示给用户看的） */
    private static final String SUBJECT_PREFIX = "校园点餐 ";

    /**
     * {@code payExpireTime} 缺失时的兜底有效期。
     * <p>
     * 直接取上限：既然超过 {@link #MAX_TIMEOUT_MINUTES} 一律会被截断，
     * 「兜底」再取更大的值没有任何意义，只会让日志多一条无用的 WARN。
     */
    private static final long FALLBACK_TIMEOUT_MINUTES = MAX_TIMEOUT_MINUTES;

    /** 兜底/取整常量：一分钟的毫秒数 */
    private static final long ONE_MINUTE_MILLIS = 60_000L;

    @Autowired
    private AlipayConfig alipayConfig;

    @Override
    public boolean isConfigured() {
        return alipayConfig.isConfigured();
    }

    // ==================================================================
    //  alipay.trade.page.pay —— 发起支付
    // ==================================================================

    @Override
    public String createPagePay(TOrder order) {
        requireConfigured();

        // 【坑 1】timeout_express 按订单的「剩余」有效期算，而不是写死一个固定时长。
        // 支付宝侧和本地 RabbitMQ 延迟队列是两个独立的计时器，口径必须对齐，
        // 否则会出现「本地已超时取消、支付宝还能付」这种需要人工介入的资金问题。
        long remainMinutes = remainingMinutes(order.getPayExpireTime());
        if (remainMinutes <= 0) {
            throw new RuntimeException("订单支付已过期，请重新下单");
        }
        // 【坑 1 的下半截】光"算剩余时间"还不够——算出来的值还要落在沙箱的硬上限里。
        // 少了这一段，待支付窗口一旦超过 15 小时，订单在最早的那几个小时里会 100% 付款失败，
        // 而且是"越早下单越付不了"这种最不容易被当成 bug 的形态。
        // 窗口已收到 15 分钟，正常下单走不到这里；拦的是存量 24h 订单和 payExpireTime 缺失的数据。
        if (remainMinutes > MAX_TIMEOUT_MINUTES) {
            log.warn("[Alipay] 订单剩余 {}m 超过上限 {}m，timeout_express 已截断 orderNo={}"
                            + "（截断后支付宝侧会先于本地到期，交易关闭则该订单号作废，只能重新下单）",
                    remainMinutes, MAX_TIMEOUT_MINUTES, order.getOrderNo());
            remainMinutes = MAX_TIMEOUT_MINUTES;
        }

        AlipayTradePagePayModel model = new AlipayTradePagePayModel();
        // 订单号本身全局唯一，直接当商户订单号，不用再造一个
        model.setOutTradeNo(order.getOrderNo());
        // 用 toPlainString 而不是 toString：BigDecimal.toString 在特定值下会输出科学计数法（如 1E+2），
        // 支付宝不认这种金额格式
        model.setTotalAmount(order.getTotalAmount().toPlainString());
        model.setSubject(SUBJECT_PREFIX + (StringUtils.hasText(order.getPickupNo())
                ? "取餐号 " + order.getPickupNo()
                : "订单 " + order.getOrderNo()));
        model.setProductCode(PRODUCT_CODE_PAGE_PAY);
        // 单位只能是 m/h/d（1m~15d），不接受小数
        model.setTimeoutExpress(remainMinutes + "m");

        AlipayTradePagePayRequest request = new AlipayTradePagePayRequest();
        // 【坑 2】notifyUrl 为空时刻意「不设置」而不是设置成空串。
        // 本地 localhost 收不到回调，塞一个假地址进去只会让支付宝按 4m/10m/20m... 的节奏
        // 重试 25 小时；不设置则该参数不下发，支付结果由「主动查询」兜底同步。
        if (StringUtils.hasText(alipayConfig.getNotifyUrl())) {
            request.setNotifyUrl(alipayConfig.getNotifyUrl());
        }
        if (StringUtils.hasText(alipayConfig.getReturnUrl())) {
            request.setReturnUrl(alipayConfig.getReturnUrl());
        }
        request.setBizModel(model);

        try {
            // pageExecute 返回的是收银台表单 HTML（不是 JSON），前端注入后 submit 即整页跳转
            String formHtml = alipayConfig.getClient().pageExecute(request).getBody();
            if (!StringUtils.hasText(formHtml)) {
                throw new RuntimeException("发起支付宝支付失败：支付宝未返回收银台表单");
            }
            log.info("[Alipay] 发起支付 orderNo={} amount={} timeout={}m",
                    order.getOrderNo(), model.getTotalAmount(), remainMinutes);
            return formHtml;
        } catch (AlipayApiException e) {
            // 这里最常见的三种失败，都是「订单不该再发起支付」的信号：
            //   ACQ.TRADE_HAS_SUCCESS —— 这笔订单其实已经付过了（回调丢了 / 用户重复点击）
            //   ACQ.TRADE_HAS_CLOSE   —— 该订单号对应的交易已关闭，支付宝侧作废，无法复用
            //   ACQ.TRADE_DATA_DIFFER —— 同订单号但金额等参数变了（说明本地订单被改过）
            // 调用方（PaymentController）会在真正下单支付之前先做一次主动查询来覆盖第一种情况，
            // 所以走到这里属于并发窗口内的兜底。
            log.error("[Alipay] 发起支付失败 orderNo={} errCode={} errMsg={}",
                    order.getOrderNo(), e.getErrCode(), e.getErrMsg(), e);
            throw new RuntimeException("发起支付宝支付失败，请稍后重试");
        }
    }

    /**
     * 计算订单还剩多少分钟到期
     *
     * @param expireTime 订单的待支付截止时间
     * @return 剩余分钟数（向上取整）；已过期返回 0
     */
    private long remainingMinutes(Date expireTime) {
        if (expireTime == null) {
            log.warn("[Alipay] 订单缺少 payExpireTime，按 {} 分钟兜底计算 timeout_express", FALLBACK_TIMEOUT_MINUTES);
            return FALLBACK_TIMEOUT_MINUTES;
        }
        long millis = expireTime.getTime() - System.currentTimeMillis();
        if (millis <= 0) {
            return 0;
        }
        // 向上取整：还剩 30 秒也该给 1m——支付宝的最小时间单位就是分钟，
        // 向下取整会算成 0 分钟，把一个「还能付」的订单直接判死
        return (millis + ONE_MINUTE_MILLIS - 1) / ONE_MINUTE_MILLIS;
    }

    // ==================================================================
    //  异步通知验签（本地计算，不发请求）
    // ==================================================================

    @Override
    public boolean verifyNotify(Map<String, String> params) {
        if (!alipayConfig.isConfigured()) {
            // 三要素都没配，说明这个通知不可能是给本环境发的，直接拒
            log.error("[Alipay] 收到异步通知，但支付三要素未配置、无法验签，已拒绝");
            return false;
        }
        try {
            // 用支付宝公钥验签：支付宝拿自己的私钥签发，我们拿它的公钥验。
            // rsaCheckV1 内部会剔除 sign / sign_type、按参数名排序拼成待验签串（这正是"签名源串"的规则）。
            // 注意验签失败与「参数被篡改」「公钥配错」是同一类表现，日志里要能区分出是走不通的哪一步。
            boolean passed = AlipaySignature.rsaCheckV1(params, alipayConfig.getAlipayPublicKey(),
                    alipayConfig.getCharset(), alipayConfig.getSignType());
            if (passed) {
                log.info("[Alipay] 异步通知验签通过 outTradeNo={} tradeStatus={}",
                        params.get("out_trade_no"), params.get("trade_status"));
            } else {
                // 最常见的两个原因：ALIPAY_PUBLIC_KEY 填成了自己的「应用公钥」；或参数被中间件改写过
                log.warn("[Alipay] 异步通知验签不通过 outTradeNo={}（先检查 ALIPAY_PUBLIC_KEY 是否为支付宝公钥）",
                        params.get("out_trade_no"));
            }
            return passed;
        } catch (AlipayApiException e) {
            log.error("[Alipay] 异步通知验签异常", e);
            return false;
        }
    }

    // ==================================================================
    //  alipay.trade.query —— 主动查询
    // ==================================================================

    @Override
    public AlipayTradeVO queryTrade(String outTradeNo) {
        requireConfigured();

        AlipayTradeQueryModel model = new AlipayTradeQueryModel();
        model.setOutTradeNo(outTradeNo);
        AlipayTradeQueryRequest request = new AlipayTradeQueryRequest();
        request.setBizModel(model);

        try {
            AlipayTradeQueryResponse response = alipayConfig.getClient().execute(request);

            if (!response.isSuccess()) {
                // 【坑 3】「交易不存在」不是错误，是正常业务情形：
                // 用户下了单但一次都没点过支付时，支付宝侧本来就没有这笔交易。
                // 返回 exists=false 让调用方自己判断，比抛异常更贴合语义
                // （同样的情况在关单接口里也会出现，见 closeTrade）。
                if (SUB_CODE_TRADE_NOT_EXIST.equals(response.getSubCode())) {
                    log.debug("[Alipay] 查询交易：交易不存在（该订单未发起过支付）outTradeNo={}", outTradeNo);
                    return AlipayTradeVO.notExists();
                }
                log.error("[Alipay] 查询交易失败 outTradeNo={} code={} subCode={} subMsg={}",
                        outTradeNo, response.getCode(), response.getSubCode(), response.getSubMsg());
                throw new RuntimeException("查询支付宝交易失败：" + response.getSubMsg());
            }

            AlipayTradeVO vo = new AlipayTradeVO();
            vo.setExists(true);
            vo.setStatus(response.getTradeStatus());
            vo.setTradeNo(response.getTradeNo());
            // 原样存支付宝返回的字符串，不在这里转 BigDecimal/double
            vo.setTotalAmount(response.getTotalAmount());
            log.info("[Alipay] 查询交易 outTradeNo={} tradeStatus={} tradeNo={} totalAmount={}",
                    outTradeNo, vo.getStatus(), vo.getTradeNo(), vo.getTotalAmount());
            return vo;
        } catch (AlipayApiException e) {
            log.error("[Alipay] 查询交易异常 outTradeNo={}", outTradeNo, e);
            throw new RuntimeException("查询支付宝交易失败，请稍后重试");
        }
    }

    // ==================================================================
    //  alipay.trade.close —— 关单
    // ==================================================================

    @Override
    public void closeTrade(String outTradeNo) {
        if (!alipayConfig.isConfigured()) {
            // 三要素没配时不可能有成功的交易，静默跳过即可，不能让取消流程报错
            log.warn("[Alipay] 支付未配置，跳过关单 outTradeNo={}", outTradeNo);
            return;
        }

        AlipayTradeCloseModel model = new AlipayTradeCloseModel();
        model.setOutTradeNo(outTradeNo);
        AlipayTradeCloseRequest request = new AlipayTradeCloseRequest();
        request.setBizModel(model);

        try {
            AlipayTradeCloseResponse response = alipayConfig.getClient().execute(request);

            if (response.isSuccess()) {
                log.info("[Alipay] 关单成功 outTradeNo={}", outTradeNo);
                return;
            }

            // 【坑 3 的同一个坑，出现在第二个接口上】「交易不存在」= 这笔订单从没发起过支付，
            // 支付宝侧本来就没有交易可关，属于正常结果。
            // 不区分的话，每个「下单后没点支付就超时取消」的订单都会刷一条 ERROR 日志——
            // 而这类订单恰恰是取消场景里的大多数，日志会被淹掉。
            if (SUB_CODE_TRADE_NOT_EXIST.equals(response.getSubCode())) {
                log.debug("[Alipay] 关单跳过：交易不存在（该订单未发起过支付）outTradeNo={}", outTradeNo);
                return;
            }

            // 其余失败（网络抖动、支付宝侧状态异常等）只记日志，不抛异常。
            // 关单是取消流程的「附属动作」：关单失败最多导致用户多付一笔需要人工退，
            // 但如果因此让「用户取消订单」本身失败，问题会更大——订单卡在待支付、
            // 本地超时消费者也删不掉，反而制造死单。
            log.error("[Alipay] 关单失败 outTradeNo={} code={} subCode={} subMsg={}",
                    outTradeNo, response.getCode(), response.getSubCode(), response.getSubMsg());
        } catch (AlipayApiException e) {
            log.error("[Alipay] 关单异常 outTradeNo={}", outTradeNo, e);
        }
    }

    // ==================================================================
    //  内部工具
    // ==================================================================

    /** 三要素缺失时给出可操作的报错，而不是让 SDK 抛一个看不懂的签名异常 */
    private void requireConfigured() {
        if (!alipayConfig.isConfigured()) {
            throw new RuntimeException("支付宝未配置：请设置环境变量 ALIPAY_APP_ID / ALIPAY_PRIVATE_KEY / ALIPAY_PUBLIC_KEY");
        }
    }
}