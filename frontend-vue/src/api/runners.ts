/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
export interface RunnerCommandSource {
  id: string
  name: string
  type: string
}

export function runnerCommand(runner: RunnerCommandSource): string {
  const central = `${window.location.protocol}//${window.location.hostname}:8090`
  return `start-runner.sh --runner-id="${runner.id}" --central-url="${central}" --runner-name="${runner.name}" --runner-type="${runner.type}"`
}

export function runnerTypeLabel(type: string): string {
  return ({ 'docker-mac': 'Docker · macOS', 'docker-windows': 'Docker · Windows', kubernetes: 'Kubernetes' } as Record<string, string>)[type] || type
}

export function runnerStatusLabel(status: string): string {
  return status === 'ATTACHED' ? 'Active · attached' : 'Waiting for runner'
}

export function runnerLastSeen(lastSeenAt?: string | null): string {
  return lastSeenAt ? `last seen ${new Date(lastSeenAt).toLocaleString()}` : 'not seen yet'
}
