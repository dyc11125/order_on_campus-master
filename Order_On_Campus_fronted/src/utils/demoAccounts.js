/**
 * 演示账号常量（仅服务于演示环境）
 *
 * ⚠️ 这不是登录功能的一部分，也不是任何意义上的技术亮点：
 *    这里写死的是【演示环境】的弱口令，与 README「演示账号」一节、以及后端
 *    AdminInitializer / UserController 创建初始账号时用的口令一一对应。
 *
 *    存在的唯一理由：访客（面试官 / 看仓库的人）clone 下来起服务后，
 *    不用回头翻文档找账号密码，登录页选一下就能进去看功能。
 *
 * ⚠️ 部署到公网前必须：改掉这些密码 → 删掉本文件 → 去掉两个登录页里的引用。
 */
export const DEMO_ACCOUNTS = [
  { key: 'student', label: '学生演示账号（2024001）', userId: '2024001', password: '123456', role: 'student' },
  { key: 'canteen_admin', label: '食堂管理员（1020）', userId: '1020', password: 'admin123', role: 'canteen_admin' },
  { key: 'system_admin', label: '系统管理员（1021）', userId: '1021', password: 'admin123', role: 'system_admin' },
]

/** 按角色过滤出下拉选项 */
export function demoAccountOptions(roles) {
  return DEMO_ACCOUNTS
    .filter(a => roles.includes(a.role))
    .map(a => ({ label: a.label, value: a.key }))
}

/** 按 key 取回完整账号（找不到返回 undefined，调用方直接 return 即可） */
export function findDemoAccount(key) {
  return DEMO_ACCOUNTS.find(a => a.key === key)
}