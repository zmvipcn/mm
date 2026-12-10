export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

export interface HealthData {
  status: string
  service?: string
  version?: string
  time?: string
}

export interface SiteConfig {
  name: string
  domain: string
  description: string
  version: string
  stack: string[]
}

const API_BASE = (import.meta.env.VITE_API_BASE || '').replace(/\/$/, '')

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const controller = new AbortController()
  const timer = window.setTimeout(() => controller.abort(), 6000)
  try {
    const response = await fetch(`${API_BASE}${path}`, {
      ...init,
      signal: controller.signal,
      headers: {
        Accept: 'application/json',
        ...init?.headers,
      },
    })
    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`)
    }
    return (await response.json()) as T
  } finally {
    window.clearTimeout(timer)
  }
}

export function fetchHealth(): Promise<ApiResponse<HealthData>> {
  return request<ApiResponse<HealthData>>('/api/healthz')
}

export function fetchSiteConfig(): Promise<ApiResponse<SiteConfig>> {
  return request<ApiResponse<SiteConfig>>('/api/site/config')
}
