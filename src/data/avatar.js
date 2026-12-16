export async function prepareAvatar(file) {
  if (!['image/jpeg', 'image/png'].includes(file.type) || file.size > 3 * 1024 * 1024) {
    throw new Error('请选择 3MB 以内的 JPG 或 PNG 图片')
  }
  const url = URL.createObjectURL(file)
  try {
    const image = new Image()
    image.src = url
    await image.decode()
    if (image.naturalWidth * image.naturalHeight > 20_000_000) throw new Error('图片尺寸过大，请选择 2000 万像素以内的图片')
    const canvas = document.createElement('canvas')
    canvas.width = canvas.height = 512
    const context = canvas.getContext('2d')
    const size = Math.min(image.naturalWidth, image.naturalHeight)
    context.drawImage(image, (image.naturalWidth - size) / 2, (image.naturalHeight - size) / 2, size, size, 0, 0, 512, 512)
    const blob = await new Promise(resolve => canvas.toBlob(resolve, 'image/png'))
    if (!blob) throw new Error('图片无法处理，请换一张图片')
    return new File([blob], 'avatar.png', { type: 'image/png' })
  } catch (error) {
    if (error instanceof DOMException) throw new Error('图片无法读取，请换一张 JPG 或 PNG 图片')
    throw error
  } finally { URL.revokeObjectURL(url) }
}
