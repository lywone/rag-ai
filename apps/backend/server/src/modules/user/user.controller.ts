/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { Body, Controller, Inject, Post } from '@nestjs/common'
import type { RegisterResponse } from '@yw-rag-ai/contracts'

import { RegisterUserDto } from './dto/register-user.dto.js'
import { UserService } from './user.service.js'

@Controller('user')
export class UserController {
    constructor(@Inject(UserService) private readonly userService: UserService) {}

    @Post('register')
    async register(@Body() body: RegisterUserDto): Promise<RegisterResponse> {
        return { data: await this.userService.register(body), success: true }
    }
}
