/** MinIO base URL */
const MINIO_BASE = 'http://localhost:9000/ecommerce-images'

/**
 * Resolve image URL.
 * If the URL is already absolute (starts with http), return as-is.
 * Otherwise prepend the MinIO base URL.
 */
export function resolveImageUrl(url: string | null | undefined): string {
  if (!url) return ''
  if (url.startsWith('http://') || url.startsWith('https://')) return url
  return `${MINIO_BASE}/${url}`
}

/** Default placeholder image when product has no image */
export const PLACEHOLDER_IMAGE =
  'https://fuss3.elemecdn.com/e/5d/4a731a90594a4af544c0c25941171jpeg.jpeg'
