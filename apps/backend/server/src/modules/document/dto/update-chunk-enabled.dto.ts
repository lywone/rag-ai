/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { IsBoolean } from 'class-validator'

export class UpdateChunkEnabledDto {
    @IsBoolean()
    enabled!: boolean
}
