/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { ConflictException, Injectable, UnauthorizedException } from '@nestjs/common'
import { InjectRepository } from '@nestjs/typeorm'
import type { AuthUser } from '@yw-rag-ai/contracts'
import { hash } from 'bcryptjs'
import { QueryFailedError, Repository } from 'typeorm'

import { UserEntity } from '../../entities/user.entity.js'
import type { RegisterUserDto } from './dto/register-user.dto.js'

const PASSWORD_SALT_ROUNDS = 12

@Injectable()
export class UserService {
    constructor(
        @InjectRepository(UserEntity)
        private readonly userRepository: Repository<UserEntity>
    ) {}

    async register(credentials: RegisterUserDto): Promise<AuthUser> {
        const existingUser = await this.userRepository.findOneBy({ username: credentials.username })
        if (existingUser) {
            throw new ConflictException('用户名已存在')
        }

        const user = this.userRepository.create({
            username: credentials.username,
            passwordHash: await hash(credentials.password, PASSWORD_SALT_ROUNDS),
        })

        try {
            return this.toAuthUser(await this.userRepository.save(user))
        } catch (error) {
            if (error instanceof QueryFailedError && this.getDriverErrorCode(error) === '23505') {
                throw new ConflictException('用户名已存在')
            }
            throw error
        }
    }

    async findForAuthentication(username: string): Promise<UserEntity | null> {
        return this.userRepository
            .createQueryBuilder('user')
            .addSelect('user.passwordHash')
            .where('user.username = :username', { username })
            .getOne()
    }

    async findPublicById(id: number): Promise<AuthUser> {
        const user = await this.userRepository.findOneBy({ id })
        if (!user) {
            throw new UnauthorizedException('登录状态已失效')
        }
        return this.toAuthUser(user)
    }

    private toAuthUser(user: UserEntity): AuthUser {
        return { id: user.id, username: user.username }
    }

    private getDriverErrorCode(error: QueryFailedError): string | undefined {
        const driverError = error.driverError as { code?: string }
        return driverError.code
    }
}
