/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { defineConfig } from 'tsdown'

export default defineConfig({
    entry: ['src/index.ts'],
    format: 'esm',
    dts: true,
    sourcemap: true,
    clean: true,
})
