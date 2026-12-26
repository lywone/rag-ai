/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { createRouter, createWebHistory } from 'vue-router'

import { useAuthStore } from '../stores/auth'

export const router = createRouter({
    history: createWebHistory(),
    routes: [
        {
            path: '/account/login',
            name: 'login',
            component: () => import('../pages/auth/AuthPage.vue'),
        },
        {
            path: '/',
            component: () => import('../layouts/WorkspaceLayout.vue'),
            meta: { requiresAuth: true },
            children: [
                {
                    path: '',
                    redirect: '/knowledge-bases',
                },
                {
                    path: 'knowledge-bases',
                    name: 'knowledge-bases',
                    component: () => import('../pages/knowledge/KnowledgeBasesPage.vue'),
                },
                {
                    path: 'knowledge-bases/:knowledgeBaseId',
                    component: () => import('../layouts/KnowledgeBaseLayout.vue'),
                    children: [
                        {
                            path: '',
                            redirect: to => `/knowledge-bases/${String(to.params.knowledgeBaseId)}/documents`,
                        },
                        {
                            path: 'documents',
                            name: 'documents',
                            component: () => import('../pages/documents/DocumentsPage.vue'),
                        },
                        {
                            path: 'documents/upload',
                            name: 'upload-document',
                            component: () => import('../pages/documents/UploadDocumentPage.vue'),
                        },
                        {
                            path: 'chunks',
                            name: 'chunks',
                            component: () => import('../pages/chunks/ChunksPage.vue'),
                        },
                    ],
                },
                {
                    path: 'documents',
                    redirect: '/knowledge-bases',
                },
                {
                    path: 'chunks',
                    redirect: '/knowledge-bases',
                },
                {
                    path: 'debug',
                    name: 'debug',
                    component: () => import('../pages/debug/DebugPage.vue'),
                },
                {
                    path: 'qa',
                    name: 'qa',
                    component: () => import('../pages/qa/KnowledgeQaPage.vue'),
                },
            ],
        },
        {
            path: '/:pathMatch(.*)*',
            redirect: '/knowledge-bases',
        },
    ],
})

router.beforeEach(to => {
    const auth = useAuthStore()
    const requiresAuth = to.matched.some(record => record.meta.requiresAuth)

    if (!requiresAuth || auth.token) {
        return true
    }

    const redirect = to.fullPath
    return {
        path: '/account/login',
        query: { redirect },
        replace: true,
    }
})
