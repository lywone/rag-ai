/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import type { ComputedRef, InjectionKey, Ref } from 'vue'
import { inject } from 'vue'

export type SidebarContext = {
    state: ComputedRef<'expanded' | 'collapsed'>
    open: Ref<boolean>
    openMobile: Ref<boolean>
    isMobile: Ref<boolean>
    toggleSidebar: () => void
}

export const SIDEBAR_KEY: InjectionKey<SidebarContext> = Symbol('sidebar')

export function useSidebar(): SidebarContext {
    const context = inject(SIDEBAR_KEY)

    if (!context) {
        throw new Error('useSidebar must be used within a SidebarProvider.')
    }

    return context
}
