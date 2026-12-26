/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { IsIn, IsOptional } from 'class-validator'

export class ServiceCallListQueryDto {
    @IsOptional()
    @IsIn(['retrieval', 'knowledge_qa'])
    capability?: 'retrieval' | 'knowledge_qa'
}
