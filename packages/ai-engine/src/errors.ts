/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

export class AiEngineError extends Error {
    constructor(message: string, options?: ErrorOptions) {
        super(message, options)
        this.name = 'AiEngineError'
    }
}
