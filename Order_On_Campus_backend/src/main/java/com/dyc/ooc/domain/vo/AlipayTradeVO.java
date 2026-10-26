package com.dyc.ooc.domain.vo;

import lombok.Data;

/**
 * 支付宝交易查询结果
 * <p>
 * 存在的意义是<b>把支付宝 SDK 的类型挡在 Service 层以内</b>：{@code alipay.trade.query} 返回的是
 * {@code AlipayTradeQueryResponse}，如果直接把它透传到 Controller，就等于把「我用的是哪个 SDK、
 * 哪个版本」写进了对外接口——将来换 SDK 或升级大版本，Controller 跟着一起改。
 * 这里只保留业务真正需要的四个字段，接口形状由我们自己定义。
 *
 * @see com.dyc.ooc.service.AlipayService#queryTrade(String)
 */
@Data
public class AlipayTradeVO {

    /** 支付宝交易状态：等待买家付款 */
    public static final String STATUS_WAIT_BUYER_PAY = "WAIT_BUYER_PAY";
    /** 支付宝交易状态：交易支付成功 */
    public static final String STATUS_SUCCESS = "TRADE_SUCCESS";
    /** 支付宝交易状态：交易结束，不可退款 */
    public static final String STATUS_FINISHED = "TRADE_FINISHED";
    /** 支付宝交易状态：未付款交易超时关闭，或支付完成后全额退款 */
    public static final String STATUS_CLOSED = "TRADE_CLOSED";

    /**
     * 支付宝侧是否存在这笔交易
     * <p>
     * false 不等于出错——用户下了单但从没点过支付时，支付宝那边本来就没有这笔交易
     * （查询会返回 {@code ACQ.TRADE_NOT_EXIST}）。关单接口遇到同一情况也是正常返回值，
     * 不能当失败处理。
     */
    private boolean exists;

    /** 交易状态，取值见上面的常量 */
    private String status;

    /** 支付宝交易号（trade_no），落库到 {@code t_order.alipay_trade_no} */
    private String tradeNo;

    /**
     * 交易金额（元）
     * <p>
     * 刻意用 String 而不是 BigDecimal/double 保存：这是支付宝原样返回的字符串，
     * 直接存下来最忠实；比对时再 {@code new BigDecimal(...)} 与订单金额 compareTo，
     * 避免中途转 double 丢精度。
     */
    private String totalAmount;

    /** 是否已支付成功（TRADE_SUCCESS / TRADE_FINISHED 都算，后者是前者到期后的终态） */
    public boolean isPaid() {
        return STATUS_SUCCESS.equals(status) || STATUS_FINISHED.equals(status);
    }

    /** 构造「交易不存在」的结果，供查询不到时直接返回 */
    public static AlipayTradeVO notExists() {
        AlipayTradeVO vo = new AlipayTradeVO();
        vo.setExists(false);
        return vo;
    }
}