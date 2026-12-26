/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { Inject, Injectable } from '@nestjs/common'
import { JwtService } from '@nestjs/jwt'
import type { AuthUser, LoginResponse } from '@yw-rag-ai/contracts'
import { compare } from 'bcryptjs'

import { UserService } from '../user/user.service.js'

@Injectable()
export class AuthService {
    constructor(
        @Inject(JwtService)
        private readonly jwtService: JwtService,
        @Inject(UserService)
        private readonly userService: UserService
    ) {}

    async validateUser(username: string, password: string): Promise<AuthUser | null> {
        if (typeof username !== 'string' || typeof password !== 'string') {
            return null
        }

        const user = await this.userService.findForAuthentication(username)
        if (!user || !(await compare(password, user.passwordHash))) {
            return null
        }
        return { id: user.id, username: user.username }
    }

    async login(user: AuthUser): Promise<LoginResponse> {
        return {
            data: {
                access_token: await this.jwtService.signAsync({ sub: user.id, username: user.username }),
                user,
            },
            success: true,
        }
    }
}
