/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { Controller, Get } from '@nestjs/common'

export type HealthResponse = {
    name: 'yw-rag-ai'
    status: 'ok'
    version: '0.1.0'
}

@Controller('health')
export class AppController {
    @Get()
    getHealth(): HealthResponse {
        return {
            name: 'yw-rag-ai',
            status: 'ok',
            version: '0.1.0',
        }
    }
}
