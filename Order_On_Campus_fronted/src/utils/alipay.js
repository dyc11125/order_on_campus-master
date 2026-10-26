import { payApi } from '@/api/pay'

/**
 * 支付宝支付的公共逻辑（三个支付入口 + 回跳页共用）
 *
 * 为什么必须单独抽一个文件：
 * 真实支付和模拟支付在「前端要做什么」上是本质不同的。模拟支付只发一个请求、改一下本地
 * 状态，页面不动；真实支付必须**整页跳走**到支付宝收银台，跳走再跳回来，Vue 组件实例
 * 连同它身上所有响应式状态（Cart.vue 的 createdOrders / payIndex 之类）**全部不存在了**。
 * 所以「跳转前把上下文存下来、跳转后读回来」这件事没法放在组件里，只能外置；
 * 而且三个入口必须行为完全一致，否则「在购物车里能付、在订单页付不了」这类问题会反复出现。
 *
 * 存储选 sessionStorage 而不是 localStorage，理由有三：
 *   1. 支付上下文是**一次会话内**的东西，不该跨天还在（localStorage 会永久留着）
 *   2. sessionStorage 是**按标签页隔离**的，用户开两个标签页各付各的互不干扰
 *   3. 整页跳到支付宝再跳回来属于**同一个标签页内的顶层导航**，sessionStorage 会原样保留
 *      （它只按「源」隔离，不管中间去过哪）
 */

/** sessionStorage 键名，带项目前缀避免同域下撞名 */
const CTX_KEY = 'ooc_pay_ctx'

/** 上下文有效期 2 小时：超时就当脏数据丢掉，别让一张昨天的"待付路标"误导今天的回跳页 */
const CTX_TTL = 2 * 60 * 60 * 1000

// ==================================================================
//  一、跳转：把收银台表单注入页面并提交
// ==================================================================

/**
 * 把后端返回的收银台表单 HTML 挂进 DOM 并提交，浏览器随即整页跳到支付宝
 *
 * 两个必须这么写的地方：
 *   1. **必须手动 submit**。`innerHTML` 注入的 `<script>` 浏览器不会执行，支付宝那段
 *      「document.forms[0].submit()」的自动提交脚本在 SPA 里根本不会跑，不手动提交就是
 *      页面毫无反应。
 *   2. **用 `HTMLFormElement.prototype.submit.call(form)` 而不是 `form.submit()`**。
 *      表单里只要有一个 `<input name="submit">`，`form.submit` 就会被那个 input 元素
 *      **遮蔽**掉，`form.submit()` 会直接抛 "not a function"。走原型链上的方法不受遮蔽影响。
 *
 * @param {string} formHtml 后端返回的收银台表单 HTML
 * @throws {Error} 表单缺失或结构异常（调用方应留在原页面并提示）
 */
export function submitAlipayForm (formHtml) {
  if (typeof formHtml !== 'string' || !formHtml.trim()) {
    throw new Error('未取到收银台表单')
  }

  const holder = document.createElement('div')
  holder.style.display = 'none'
  // 先挂到 body 再写 innerHTML：部分浏览器对游离节点上的表单不做提交
  document.body.appendChild(holder)
  holder.innerHTML = formHtml

  const form = holder.querySelector('form')
  if (!form) throw new Error('收银台表单里没有 form 元素')

  HTMLFormElement.prototype.submit.call(form)
}

// ==================================================================
//  二、上下文：跨「整页跳转」保存待支付状态
// ==================================================================

/**
 * 保存支付上下文
 *
 * **必须在发起支付请求之前调用**——请求一旦成功，页面立刻就跳走了，
 * 没有任何机会再往 sessionStorage 里写东西。
 *
 * @param {{orderIds: number[], index: number, from: string}} ctx
 *        orderIds 这一批要付的订单（购物车多窗口下单时是多个，其余场景只有一个）
 *        index    当前付到第几个
 *        from     全部付完后回到哪个页面（如 '/cart'、'/orders'、'/orders/12'）
 */
export function savePayContext (ctx) {
  try {
    sessionStorage.setItem(CTX_KEY, JSON.stringify({ ...ctx, createdAt: Date.now() }))
  } catch {
    // 浏览器隐私模式 / 存储被禁用时 sessionStorage 会抛异常。
    // 这里静默降级：支付本身还能走通，只是回跳后恢复不了上下文（回跳页有兜底）
  }
}

/**
 * 读回支付上下文；脏数据、结构不对、已过期一律返回 null 并顺手清掉
 * @returns {{orderIds: number[], index: number, from: string}|null}
 */
export function readPayContext () {
  let raw = null
  try { raw = sessionStorage.getItem(CTX_KEY) } catch { return null }
  if (!raw) return null

  let ctx = null
  try { ctx = JSON.parse(raw) } catch { clearPayContext(); return null }

  // 结构校验：手改过的、被别的代码覆盖过的、JSON 解析出来是个字符串的，全部挡掉，
  // 免得回跳页拿到半个对象之后在渲染时才炸（那时已经很难定位了）
  const wellFormed = !!ctx
    && Array.isArray(ctx.orderIds) && ctx.orderIds.length > 0
    && Number.isInteger(ctx.index) && ctx.index >= 0 && ctx.index < ctx.orderIds.length
  if (!wellFormed) { clearPayContext(); return null }

  if (!ctx.createdAt || Date.now() - ctx.createdAt > CTX_TTL) {
    clearPayContext()
    return null
  }

  return ctx
}

/** 清掉支付上下文（一笔都不剩、或者用户放弃时调用） */
export function clearPayContext () {
  try { sessionStorage.removeItem(CTX_KEY) } catch { /* 同 savePayContext */ }
}

// ==================================================================
//  三、发起支付：三个入口共用的完整动作
// ==================================================================

/**
 * 发起支付宝支付并整页跳到收银台
 *
 * 调用方拿到 `ok === false` 时**留在原页面**，并按下述规则决定要不要弹提示：
 *   - `toasted === true`：这条错误经由 request.js 的 axios 拦截器**已经弹过一次**了，
 *     调用方再弹一次就是两条一模一样的提示，应当跳过；
 *   - 没有 `toasted`：这条错误没经过拦截器（如收银台表单解析失败），调用方必须自己弹。
 * 拿到 `ok === true` 时页面正在跳走，之后别再做任何事。
 *
 * **失败时不清上下文**（这里曾经写错成"失败就清掉，别留旧路标"，后来改掉了）：
 * 回跳页**每次都会重新向后端查真实状态**，它只拿上下文来定位"是哪一单、还有几笔、
 * 全付完回哪去"，从不拿上下文判断"付没付"。所以一张旧路标**不可能导出一个错误的支付结论**，
 * 它只会丢信息——用户在"继续支付下一笔"时遇到网络抖动，就会被连游标一起丢掉，
 * 再也找不回"还剩几笔没付"。
 * 于是上下文的生命周期只有两种结束方式：**用户明确结束，或者超过 2 小时过期**。
 *
 * 成功时更不能清——回跳页正要读它。
 *
 * @param {number} orderId 订单ID
 * @param {{orderIds: number[], index: number, from: string}} [ctx] 支付上下文
 * @returns {Promise<{ok: boolean, msg?: string, toasted?: boolean}>}
 */
export async function startAlipayPay (orderId, ctx) {
  if (ctx) savePayContext(ctx)

  let res
  try {
    res = await payApi.create(orderId)
  } catch (e) {
    // 只有 401/403（拦截器已跳登录页）和网络异常会走到这里。
    // 这两种情况 request.js 的错误拦截器都已经弹过 toast，标 toasted 免得调用方再弹一条。
    return { ok: false, msg: e?.message || '发起支付失败', toasted: true }
  }

  // 业务失败也**不能往下走**：比如后端判出这单其实已经付过了，会把用户挡在收银台外面，
  // 这时候还是照旧 submit 表单的话，用户会在支付宝那边看到 ACQ.TRADE_HAS_SUCCESS。
  if (res.code !== 200) {
    // 业务错误码同样是拦截器弹的（!isSuccess 时走 errorToast(msg)），一并标上
    return { ok: false, msg: res.msg || '发起支付失败', toasted: true }
  }

  // 这里也要接住异常：本函数的契约是「永远返回 {ok}，绝不往外抛」，
  // 三个调用方都是直接 `const r = await startAlipayPay(...)` 再判 r.ok 的，
  // 一旦抛出就成了 unhandled rejection，用户看到的是页面毫无反应。
  try {
    submitAlipayForm(res.data)
  } catch (e) {
    // 注意这里**刻意不标 toasted**：表单解析失败发生在本函数内部，没经过 axios 拦截器，
    // 没有任何人弹过这条错误，调用方必须自己弹，否则用户点了按钮毫无反应。
    return { ok: false, msg: e?.message || '收银台表单解析失败' }
  }

  // 走到这里浏览器已经开始整页跳转了，这行之后不该再有别的事
  return { ok: true }
}