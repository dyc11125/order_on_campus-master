package com.dyc.ooc.config;

import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * 支付宝沙箱支付配置
 * <p>
 * 配置来源全部走环境变量（{@code ALIPAY_*}），与项目现有 {@code DB_*} / {@code REDIS_*} 一个风格——
 * 密钥不能进 git。
 * <p>
 * <b>三个刻意的设计</b>：
 * <ol>
 *   <li><b>三要素缺失不阻断启动</b>：APPID / 应用私钥 / 支付宝公钥 任意一个没配，
 *       只打一条 WARN、client 保持 null，后端照常提供数据库/缓存/秒杀等全部功能。
 *       支付接口自己判断 {@link #isConfigured()} 后返回「支付宝未配置」——
 *       不该让一个还没申请下来的密钥把整个应用拖垮。</li>
 *   <li><b>不用 @Bean 返回 null</b>：Spring 对「@Bean 方法返回 null」的处理是注册一个
 *       NullBean，注入端必须配 {@code @Autowired(required = false)} / ObjectProvider 才拿得到 null，
 *       行为隐晦。这里改成普通字段 + {@link #isConfigured()} 显式判断，读代码就能看懂。
 *       参考：问题 15 的 {@code @ConditionalOnBean} 陷阱，同属「Spring 的隐式行为不如显式写清楚」。</li>
 *   <li><b>网关地址有默认值且指向沙箱</b>：{@code https://openapi-sandbox.dl.alipaydev.com/gateway.do}
 *       是支付宝官方文档给的沙箱固定地址，与生产网关不同。写进默认值意味着本地零配置即可联调；
 *       将来真要上线，只改一个环境变量，不动代码。</li>
 * </ol>
 *
 * @see com.dyc.ooc.service.impl.AlipayServiceImpl
 */
@Slf4j
@Configuration
@Getter
public class AlipayConfig {

    /** 沙箱应用 APPID */
    @Value("${alipay.app-id:}")
    private String appId;

    /** 应用私钥（PKCS8，一行字符串） */
    @Value("${alipay.private-key:}")
    private String privateKey;

    /**
     * 支付宝公钥
     * <p>
     * 注意不是自己生成的那把「应用公钥」——应用公钥填到沙箱应用页面上，
     * 页面回显给你的这把才是「支付宝公钥」，验签用它。两把搞混的症状是验签永远失败。
     */
    @Value("${alipay.alipay-public-key:}")
    private String alipayPublicKey;

    /** 网关地址，默认沙箱 */
    @Value("${alipay.gateway-url:https://openapi-sandbox.dl.alipaydev.com/gateway.do}")
    private String gatewayUrl;

    /**
     * 异步通知地址
     * <p>
     * 必须公网可达——本地 localhost 收不到。留空时创建交易不携带该参数，
     * 避免支付宝往一个假地址反复重试；支付结果由「主动查询」兜底同步。
     */
    @Value("${alipay.notify-url:}")
    private String notifyUrl;

    /** 同步回跳地址：支付完成后浏览器跳回这里 */
    @Value("${alipay.return-url:}")
    private String returnUrl;

    @Value("${alipay.sign-type:RSA2}")
    private String signType;

    @Value("${alipay.charset:UTF-8}")
    private String charset;

    @Value("${alipay.format:json}")
    private String format;

    /** 支付宝客户端；未配置时为 null，调用方先用 {@link #isConfigured()} 判断 */
    private AlipayClient client;

    @PostConstruct
    public void init() {
        if (!StringUtils.hasText(appId) || !StringUtils.hasText(privateKey)
                || !StringUtils.hasText(alipayPublicKey)) {
            log.warn("[Alipay] 支付未配置：缺少 ALIPAY_APP_ID / ALIPAY_PRIVATE_KEY / ALIPAY_PUBLIC_KEY 之一，"
                    + "支付接口将返回「支付宝未配置」，其余功能不受影响。"
                    + "（本地运行：三样填在项目根目录的 .env 里，由 application.yml 的 spring.config.import 导入，"
                    + "改完必须重启后端才生效）");
            return;
        }
        this.client = new DefaultAlipayClient(gatewayUrl, appId, privateKey, format, charset,
                alipayPublicKey, signType);
        log.info("[Alipay] 客户端初始化完成 appId={} gateway={} notifyUrl={}", appId, gatewayUrl,
                StringUtils.hasText(notifyUrl) ? notifyUrl : "(未配置 → 回跳后走主动查询兜底)");
    }

    /** 三要素是否齐备 */
    public boolean isConfigured() {
        return client != null;
    }
}