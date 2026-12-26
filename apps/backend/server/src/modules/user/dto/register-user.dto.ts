/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { IsString, Length, Matches } from 'class-validator'

export class RegisterUserDto {
    @IsString()
    @Length(3, 50, { message: '用户名长度需要在 3 到 50 个字符之间' })
    @Matches(/^[a-zA-Z0-9_-]+$/, { message: '用户名只能包含字母、数字、下划线和连字符' })
    username!: string

    @IsString()
    @Length(8, 72, { message: '密码长度需要在 8 到 72 个字符之间' })
    password!: string
}
