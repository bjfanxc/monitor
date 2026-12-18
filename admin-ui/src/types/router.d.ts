import 'vue-router'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    icon?: string
    public?: boolean
    permissions?: string[]
    roles?: string[]
    noCache?: boolean
    breadcrumb?: boolean
    activeMenu?: string
    affix?: boolean
    link?: string
  }
}

export {}
