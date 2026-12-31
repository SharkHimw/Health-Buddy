export async function loadAvatarImage(file) {
  if (!['image/jpeg', 'image/png'].includes(file.type) || file.size > 3 * 1024 * 1024) {
    throw new Error('请选择 3MB 以内的 JPG 或 PNG 图片')
  }
  const url = URL.createObjectURL(file)
  try {
    const image = new Image()
    image.src = url
    await image.decode()
    if (image.naturalWidth * image.naturalHeight > 20_000_000) throw new Error('图片尺寸过大，请选择 2000 万像素以内的图片')
    return image
  } catch (error) {
    if (error instanceof DOMException) throw new Error('图片无法读取，请换一张 JPG 或 PNG 图片')
    throw error
  } finally { URL.revokeObjectURL(url) }
}

export async function exportAvatar(canvas) {
  const blob = await new Promise(resolve => canvas.toBlob(resolve, 'image/png'))
  if (!blob) throw new Error('无法生成头像，请重新调整后再试。')
  return new File([blob], 'avatar.png', { type: 'image/png' })
}
