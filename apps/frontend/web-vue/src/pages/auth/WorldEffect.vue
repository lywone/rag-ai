<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

import { cn } from '../../lib/utils'

const props = defineProps<{ yi?: 'yin' | 'yang' }>()

const canvasContainer = ref<HTMLDivElement | null>(null)

const dustColor = computed(() => (props.yi === 'yang' ? '255, 255, 255' : '24, 24, 27'))
const containerClass = computed(() => (props.yi === 'yang' ? 'left-0 bg-zinc-900' : 'right-0 -z-[1] bg-muted'))

type Particle = {
    x: number
    y: number
    size: number
    speedX: number
    speedY: number
    opacity: number
    update: () => void
    draw: (context: CanvasRenderingContext2D) => void
}

let cleanup: (() => void) | undefined

onMounted(() => {
    const container = canvasContainer.value
    if (!container) {
        return
    }

    const canvas = document.createElement('canvas')
    container.appendChild(canvas)
    const context = canvas.getContext('2d')
    if (!context) {
        return
    }

    canvas.width = container.clientWidth
    canvas.height = container.clientHeight

    let particles: Particle[] = []
    let animationFrameId = 0
    const mouse: { x?: number; y?: number } = {}
    const containerRect = container.getBoundingClientRect()
    const color = dustColor.value

    class ParticleClass implements Particle {
        x: number
        y: number
        size: number
        speedX: number
        speedY: number
        opacity: number

        constructor() {
            this.x = mouse.x ?? 0
            this.y = mouse.y ?? 0
            this.size = Math.random() * 10 + 1
            this.speedX = Math.random() * 3 - 1.5
            this.speedY = Math.random() * 3 - 1.5
            this.opacity = 1
        }

        update() {
            this.x += this.speedX
            this.y += this.speedY
            this.size *= 0.98
            this.opacity -= 0.02
        }

        draw(ctx: CanvasRenderingContext2D) {
            ctx.strokeStyle = `rgba(${color}, ${this.opacity})`
            ctx.lineWidth = 2
            ctx.beginPath()
            ctx.moveTo(this.x, this.y)
            ctx.lineTo(this.x - this.speedX * 10, this.y - this.speedY * 10)
            ctx.stroke()
        }
    }

    const moveHandler = (event: MouseEvent) => {
        mouse.x = event.x - containerRect.left
        mouse.y = event.y

        for (let index = 0; index < 5; index++) {
            particles.push(new ParticleClass())
        }
    }

    const handleParticles = () => {
        particles = particles.filter(particle => {
            particle.update()
            particle.draw(context)
            return particle.size > 0.2 && particle.opacity > 0
        })
    }

    const animate = () => {
        context.clearRect(0, 0, canvas.width, canvas.height)
        handleParticles()
        animationFrameId = requestAnimationFrame(animate)
    }

    const resizeHandler = () => {
        canvas.width = container.clientWidth
        canvas.height = container.clientHeight
    }

    window.addEventListener('mousemove', moveHandler)
    window.addEventListener('resize', resizeHandler)
    animate()

    cleanup = () => {
        cancelAnimationFrame(animationFrameId)
        window.removeEventListener('mousemove', moveHandler)
        window.removeEventListener('resize', resizeHandler)
        canvas.remove()
    }
})

onBeforeUnmount(() => {
    cleanup?.()
    cleanup = undefined
})
</script>

<template>
    <div ref="canvasContainer" :class="cn('pointer-events-none absolute h-screen w-1/2', containerClass)" />
</template>
