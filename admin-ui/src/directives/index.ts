import type { App } from 'vue'
import { hasPermi, hasRole } from './permission'

export function setupDirectives(app: App): void {
  app.directive('hasPermi', hasPermi)
  app.directive('hasRole', hasRole)
}
