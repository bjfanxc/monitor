declare module 'vue-cropper' {
  import type { DefineComponent } from 'vue'

  export const VueCropper: DefineComponent<Record<string, unknown>>
  const globalCropper: {
    version: string
    install: (app: unknown) => void
    VueCropper: typeof VueCropper
  }
  export default globalCropper
}
