export interface UserInfo {
  userId?: number | string
  userName?: string
  nickName?: string
  avatar?: string
  email?: string
  phonenumber?: string
  dept?: {
    deptId?: number
    deptName?: string
  }
}
