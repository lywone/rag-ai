<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<template>
    <div
        class="pointer-events-none absolute top-1/2 left-1/2 z-10 h-[200px] w-[200px] -translate-x-[100px] -translate-y-[100px] rotate-[180deg] scale-y-[-1]"
    >
        <svg class="custom-rotate" width="200" height="200" viewBox="0 0 200 200" xmlns="http://www.w3.org/2000/svg">
            <circle cx="100" cy="100" r="100" fill="hsl(var(--primary))" />
            <path d="M 100,0 A 100,100 0 0,1 100,200 A 50,50 0 0,0 100,100 A 50,50 0 0,1 100,0" fill="white" />
            <circle cx="100" cy="50" r="12.5" fill="hsl(var(--primary))" />
            <circle cx="100" cy="150" r="12.5" fill="white" />
        </svg>
    </div>
</template>

<style>
@keyframes custom-rotate {
    from {
        transform: rotate(0deg);
    }
    to {
        transform: rotate(-360deg);
    }
}

.custom-rotate {
    animation: custom-rotate 3s linear infinite;
}
</style>
