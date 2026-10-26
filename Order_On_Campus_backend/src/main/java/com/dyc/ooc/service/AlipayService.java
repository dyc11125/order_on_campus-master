package com.dyc.ooc.service;

import com.dyc.ooc.domain.pojo.TOrder;
import com.dyc.ooc.domain.vo.AlipayTradeVO;

import java.util.Map;

/**
 * 支付宝网关适配器
 * <p>
 * <b>刻意只做「翻译」，不做任何业务编排</b>：本接口的实现<b>只依赖 {@link com.dyc.ooc.config.AlipayConfig}，
 * 不注入任何业务 Service</b>（不碰 TOrderService、不碰 Mapper）。原因有两个：
 * <ol>
 *   <li>业务侧的取消链路（超时消费者 / 用户主动取消）反过来要调这里的 {@link #closeTrade}，
 *       如果这里再依赖 TOrderService，就构成循环依赖；</li>
 *   <li>网关适配器越"哑"，越好测、越不容易被业务规则污染——它只回答"支付宝那边现在是什么状态"，
 *       "这个状态该怎么落到订单上"是 Service / Controller 的事。</li>
 * </ol>
 * <p>
 * 四个方法对应支付宝开放平台的四个接口，一一对应、不重不漏：
 * <table border="1">
 *   <tr><th>本接口方法</th><th>支付宝接口</th><th>方向</th></tr>
 *   <tr><td>{@link #createPagePay}</td><td>{@code alipay.trade.page.pay}</td><td>我们 → 支付宝</td></tr>
 *   <tr><td>{@link #queryTrade}</td><td>{@code alipay.trade.query}</td><td>我们 → 支付宝</td></tr>
 *   <tr><td>{@link #closeTrade}</td><td>{@code alipay.trade.close}</td><td>我们 → 支付宝</td></tr>
 *   <tr><td>{@link #verifyNotify}</td><td>{@code AlipaySignature.rsaCheckV1}（本地计算，不发请求）</td><td>支付宝 → 我们</td></tr>
 * </table>
 *
 * @see com.dyc.ooc.service.impl.AlipayServiceImpl
 * @see com.dyc.ooc.domain.vo.AlipayTradeVO
 */
public interface AlipayService {

    /**
     * 支付宝三要素（APPID / 应用私钥 / 支付宝公钥）是否已配置
     * <p>
     * 未配置时后端照样能启动，只有支付相关接口不可用。调用方（Controller）应当先问这一句，
     * 返回明确的「支付宝未配置」，而不是让 {@link #createPagePay} 抛异常出去。
     *
     * @return true = 可以调用本接口的其余方法
     */
    boolean isConfigured();

    /**
     * 生成电脑网站支付的收银台表单（{@code alipay.trade.page.pay}）
     * <p>
     * 返回的是一段 HTML 表单，前端注入 dom 后手动 {@code submit()} 即整页跳到支付宝收银台。
     *
     * @param order 待支付订单，用 {@code orderNo} 作 {@code out_trade_no}、{@code totalAmount} 作金额
     * @return 收银台表单 HTML
     * @throws RuntimeException 支付已过期 / 未配置 / 支付宝接口调用失败
     */
    String createPagePay(TOrder order);

    /**
     * 校验异步通知的 RSA2 签名（{@code AlipaySignature.rsaCheckV1}）
     * <p>
     * 只做"这条通知确实来自支付宝、且中途没被改动"这一件事，不判断交易状态、不落库。
     * <p>
     * <b>入参必须是支付宝回传的原始参数集</b>——{@code rsaCheckV1} 会剔除 {@code sign}/{@code sign_type}、
     * 按参数名排序后拼成待验签串。中途若经过 {@code Map → Bean → Map} 之类的转换，
     * 参数集合或顺序发生变化就会验签失败。
     *
     * @param params 支付宝 POST 回传的全部参数（原样，不要预处理）
     * @return true = 验签通过
     */
    boolean verifyNotify(Map<String, String> params);

    /**
     * 主动查询交易真实状态（{@code alipay.trade.query}）
     * <p>
     * 这是本地开发环境下"支付结果同步"的主力：支付宝回调打不进 {@code localhost}，
     * 用户从收银台跳回来时由前端触发本方法，反向去问支付宝"这笔到底付了没"。
     * <p>
     * <b>交易不存在不是异常</b>——用户下单后一次都没点过支付时，支付宝侧本来就没有这笔交易，
     * 返回 {@link AlipayTradeVO#isExists()} 为 false 的结果，由调用方自行判断。
     *
     * @param outTradeNo 商户订单号（本项目用 {@code t_order.order_no}）
     * @return 交易状态；支付宝没有这笔交易时 exists=false
     * @throws RuntimeException 未配置 / 网络异常 / 支付宝返回了「交易不存在」以外的业务错误
     */
    AlipayTradeVO queryTrade(String outTradeNo);

    /**
     * 关闭支付宝侧交易（{@code alipay.trade.close}）
     * <p>
     * 订单超时自动取消、用户主动取消时必须调用，否则<b>订单在本地已经取消了，用户还能继续付款</b>。
     * <p>
     * <b>两个必须知道的约束：</b>
     * <ol>
     *   <li><b>本方法不抛异常</b>——关单是取消流程的附属动作，关单失败绝不能让"取消订单"这件事本身失败，
     *       所有失败都在实现里记日志后吞掉。调用方不需要写 try-catch。</li>
     *   <li><b>只在订单真的被取消时调用</b>——一旦关单，{@code out_trade_no} 就被作废，
     *       再用同一个订单号发起支付会返回 {@code ACQ.TRADE_HAS_CLOSE}（交易已关闭）。
     *       所以<b>绝不能为了处理"用户重复点击支付"去关单</b>：支付宝侧对同一订单号 + 同参数的
     *       重复请求本来就是幂等的，直接复用即可。</li>
     * </ol>
     *
     * @param outTradeNo 商户订单号（本项目用 {@code t_order.order_no}）
     */
    void closeTrade(String outTradeNo);
}