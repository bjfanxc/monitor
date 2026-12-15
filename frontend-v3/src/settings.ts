export interface DefaultSettings {
  /** 网页标题 */
  title: string
  /** 主题色 */
  theme: string
  /** 侧边栏主题 深色主题theme-dark，浅色主题theme-light */
  sideTheme: string
  /** 系统布局配置 */
  showSettings: boolean
  /** 菜单导航模式 1、纯左侧 2、混合（左侧+顶部） 3、纯顶部 */
  navType: number
  /** 是否显示 tagsView */
  tagsView: boolean
  /** 持久化标签页 */
  tagsViewPersist: boolean
  /** 显示页签图标 */
  tagsIcon: boolean
  /** 标签页样式：card 卡片（默认）、chrome 谷歌浏览器风格 */
  tagsViewStyle: string
  /** 是否固定头部 */
  fixedHeader: boolean
  /** 是否显示logo */
  sidebarLogo: boolean
  /** 是否显示动态标题 */
  dynamicTitle: boolean
  /** 是否显示底部版权 */
  footerVisible: boolean
  /** 底部版权文本内容 */
  footerContent: string
}

const defaultSettings: DefaultSettings = {
  title: import.meta.env.VITE_APP_TITLE,
  theme: '#409EFF',
  sideTheme: 'theme-light',
  showSettings: true,
  navType: 1,
  tagsView: true,
  tagsViewPersist: false,
  tagsIcon: false,
  tagsViewStyle: 'card',
  fixedHeader: true,
  sidebarLogo: true,
  dynamicTitle: false,
  footerVisible: false,
  footerContent: 'Copyright © 2026 MonitorApps. All Rights Reserved.',
}

export default defaultSettings
