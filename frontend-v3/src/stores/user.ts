import { defineStore } from 'pinia'
import {
  getInfo as getInfoApi,
  login as loginApi,
  logout as logoutApi,
  type GetInfoResponse,
  type LoginParams,
} from '@/api/auth'
import { getToken, removeToken, setToken } from '@/utils/auth'
import { isHttp } from '@/utils/validate'
import defaultAvatar from '@/assets/images/profile.jpg'

interface UserState {
  token: string
  id: string
  name: string
  nickName: string
  avatar: string
  roles: string[]
  permissions: string[]
  isDefaultModifyPwd: boolean
  isPasswordExpired: boolean
  infoLoaded: boolean
  /** 兼容已有页面读取 */
  userId: string
  userName: string
}

export const useUserStore = defineStore('user', {
  state: (): UserState => ({
    token: getToken() ?? '',
    id: '',
    name: '',
    nickName: '',
    avatar: '',
    roles: [],
    permissions: [],
    isDefaultModifyPwd: false,
    isPasswordExpired: false,
    infoLoaded: false,
    userId: '',
    userName: '',
  }),
  getters: {
    displayName: (state): string => state.nickName || state.name || '用户',
  },
  actions: {
    async login(params: LoginParams): Promise<void> {
      const res = await loginApi({
        username: params.username.trim(),
        password: params.password,
        code: params.code,
        uuid: params.uuid,
      })
      this.token = res.token ?? ''
      if (this.token) {
        setToken(this.token)
      }
    },
    async getInfo(): Promise<GetInfoResponse> {
      const res = await getInfoApi()
      const user = res.user
      if (user) {
        const userId = user.userId != null ? String(user.userId) : ''
        this.id = userId
        this.userId = userId
        this.name = user.userName ?? ''
        this.userName = user.userName ?? ''
        this.nickName = user.nickName ?? ''
        const avatar = user.avatar ?? ''
        if (avatar && !isHttp(avatar)) {
          this.avatar = import.meta.env.VITE_APP_BASE_API + avatar
        } else {
          this.avatar = avatar
        }
      }
      if (!this.avatar) {
        this.avatar = defaultAvatar
      }
      this.roles = res.roles && res.roles.length > 0 ? res.roles : ['ROLE_DEFAULT']
      this.permissions = res.permissions ?? []
      this.isDefaultModifyPwd = Boolean(res.isDefaultModifyPwd)
      this.isPasswordExpired = Boolean(res.isPasswordExpired)
      this.infoLoaded = true
      return res
    },
    async logout(): Promise<void> {
      try {
        await logoutApi()
      } finally {
        this.resetState()
        removeToken()
      }
    },
    fedLogOut(): void {
      this.resetState()
      removeToken()
    },
    resetState(): void {
      this.token = ''
      this.id = ''
      this.name = ''
      this.nickName = ''
      this.avatar = ''
      this.roles = []
      this.permissions = []
      this.isDefaultModifyPwd = false
      this.isPasswordExpired = false
      this.infoLoaded = false
      this.userId = ''
      this.userName = ''
    },
  },
})
