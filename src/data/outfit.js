import hat from '../assets/inventory/hat.svg?raw'
import bow from '../assets/inventory/bow.svg?raw'
import scarf from '../assets/inventory/scarf.svg?raw'
import collar from '../assets/inventory/collar.svg?raw'
import star from '../assets/inventory/star.svg?raw'

// 使用原始画布中的锚点，配件随宠物本身缩放，不依赖手机的尺寸。
const fittings = {
  baby:   { hat: [130, 41, 103], bow: [161, 132, 68], scarf: [123, 116, 92] },
  youth:  { hat: [146, 22, 106], bow: [174, 119, 72], scarf: [147, 98, 86] },
  adult:  { hat: [169, 9, 96],  bow: [184, 105, 74], scarf: [161, 92, 88] },
  CAT:    { hat: [66, -5, 144], bow: [94, 151, 92], scarf: [81, 143, 118] },
  RABBIT: { hat: [69, 9, 140],  bow: [94, 155, 92], scarf: [81, 149, 118] },
}
function layer(svg, [x, y, width]) {
  return svg.replace('<svg ', '<svg x="' + x + '" y="' + y + '" width="' + width + '" height="' + width +
    '" preserveAspectRatio="xMidYMin meet" ')
}
export function dressed(art, equipment, species, stage, pose) {
  if (!equipment) return art
  const goose = species === 'GOOSE'
  const fit = fittings[goose ? stage : species]
  if (!fit) return art
  let outfit = ''
  // 运动和生病等动作有独立的逐帧轮廓，避免在这些姿势上覆盖固定的衣帽。
  if (!goose || ['awake', 'idle', 'sleeping', 'scarf'].includes(pose)) {
    if (equipment.neck === 'scarf' && pose !== 'scarf') outfit += layer(goose ? collar : scarf, fit.scarf)
    if (equipment.neck === 'bow') outfit += layer(bow, fit.bow)
    if (equipment.head === 'hat') outfit += layer(hat, fit.hat)
  }
  if (equipment.scene === 'star') outfit += layer(star, goose ? [62, 84, 42] : [14, 74, 45])
  if (!outfit) return art
  if (goose && pose === 'sleeping') {
    const i = art.lastIndexOf('</g>')
    if (stage === 'adult' && i > 0) return art.slice(0, i) + outfit + art.slice(i)
  }
  return art.replace('</svg>', outfit + '</svg>')
}
