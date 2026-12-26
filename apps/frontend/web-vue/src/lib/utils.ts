/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { type ClassValue, clsx } from 'clsx'
import { twMerge } from 'tailwind-merge'

export type { ClassValue }

export function cn(...values: ClassValue[]) {
    return twMerge(clsx(values))
}
