/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { describe, expect, it } from 'vitest'

import { AppController } from '../src/app.controller'

describe('AppController', () => {
    it('返回服务健康状态', () => {
        expect(new AppController().getHealth()).toEqual({
            name: 'yw-rag-ai',
            status: 'ok',
            version: '0.1.0',
        })
    })
})
