// 相册图片也重新绘制为 JPEG，统一方向和尺寸，不上传原文件名或 EXIF。
export async function prepareMealPhoto(file) {
  if (!file?.size || file.size > 25 * 1024 * 1024) throw new Error('请选择 25MB 以内的照片。')
  const url = URL.createObjectURL(file)
  try {
    const image = new Image()
    image.src = url
    await image.decode()
    const scale = Math.min(1, 1440 / Math.max(image.naturalWidth, image.naturalHeight))
    const canvas = document.createElement('canvas')
    canvas.width = Math.max(1, Math.round(image.naturalWidth * scale))
    canvas.height = Math.max(1, Math.round(image.naturalHeight * scale))
    const ctx = canvas.getContext('2d')
    ctx.fillStyle = '#fff'
    ctx.fillRect(0, 0, canvas.width, canvas.height)
    ctx.drawImage(image, 0, 0, canvas.width, canvas.height)
    const jpeg = await new Promise(resolve => canvas.toBlob(resolve, 'image/jpeg', 0.86))
    if (!jpeg?.size || jpeg.size > 3 * 1024 * 1024) throw new Error()
    return jpeg
  } catch {
    throw new Error('这张照片无法处理，请换一张 JPG 或 PNG 照片。')
  } finally {
    URL.revokeObjectURL(url)
  }
}

export function createMealRecognizer(request, prepare = prepareMealPhoto) {
  return async (photo, signal) => {
    const jpeg = await prepare(photo)
    if (signal?.aborted) return
    const body = new FormData()
    body.append('file', jpeg, 'meal.jpg')
    body.append('sharePhoto', 'true')
    return request('/api/meals/recognize', { method: 'POST', body, timeoutMs: 45000, signal })
  }
}
