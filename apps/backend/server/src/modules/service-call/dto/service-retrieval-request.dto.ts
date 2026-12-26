/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { IsNotEmpty, IsString, MaxLength } from 'class-validator'

export class ServiceRetrievalRequestDto {
    @IsString()
    @IsNotEmpty()
    @MaxLength(1500)
    query!: string
}
