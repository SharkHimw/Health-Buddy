export function findHelpGroup(topic) {
  return helpGroups.find(group => group.id === topic || group.items.some(item => item.id === topic))
}

export function searchHelp(keyword) {
  const term = keyword.trim().toLowerCase()
  return helpGroups.flatMap(({ name, items }) => items.filter(({ question, answer, costs = [] }) => {
    const rates = costs.map(([action, amount]) => action + ' ' + amount + '%')
    return [name, question, answer, ...rates].join(' ').toLowerCase().includes(term)
  }))
}

export const guides = [
  { id: 'chat', title: '和宠物聊天', steps: [
    ['phone', '点首页宠物名字旁的手机。'],
    ['send', '输入问题，点箭头发送。'],
    ['battery', '点顶部电池，查看或补充电量。'],
  ] },
  { id: 'exercise', title: '开始运动', steps: [
    ['actions', '选步行或跑步，点「去运动」。'],
    ['finish', '长按结束 1.5 秒，再点「保存记录」。'],
  ] },
  { id: 'food', title: '记录饮食', steps: [
    ['food', '在首页点「食物」。'],
    ['meal', '拍照识别、从相册选或手动记录。'],
    ['confirm', '可勾选分享给宠物，再点「确认记录」。'],
  ] },
  { id: 'pet', title: '查看成长', steps: [
    ['pet', '点首页右侧的小芽。'],
    ['growth', '查看升级进度，切换到日记或图鉴。'],
  ] },
  { id: 'plan', title: '制定计划', steps: [
    ['plans', '在「记录」底部点「创建大计划」。'],
    ['week', '选计划类型和周期，添加任务后保存。'],
  ] },
  { id: 'schedule', title: '安排时间表', steps: [
    ['schedule', '在首页点「时间表」。'],
    ['new-table', '点「新建时间表」。'],
    ['period', '安排好饮食和休息，再点「使用时间表」。'],
  ] },
  { id: 'records', title: '回顾记录', steps: [
    ['stats', '在「记录」切换周、月、年查看统计。'],
    ['history', '点右上角的「历史记录」查看明细。'],
  ] },
  { id: 'my', title: '集市与订单', steps: [
    ['cart', '在「集市」选好商品，加入购物车。'],
    ['orders', '模拟下单后，在「我的」查看全部订单。'],
  ] },
]

export const helpGroups = [
  {
    id: 'chat', name: '聊天电量',
    items: [
      { id: 'cost', question: '每次聊天耗多少电？', answer: '查统计、手动编辑和保存免费。AI 失败不扣电。',
        costs: [['聊天或补充需求', 4], ['AI 修改草稿', 5], ['AI 分析运动', 8], ['生成或重做计划', 12]] },
      { id: 'recharge', question: '怎样给宠物手机充电？', answer: '点聊天页顶部的电池，再点「充入」。每天北京时间零点会自动充满，剩余备用电量同时清空。' },
      { id: 'reserve', question: '怎么获得备用电量？', answer: '完成单日和周计划里当天的全部运动，获得 5% 备用电量。每周第 5 个达标日再得 15%，周一重新计数。' },
      { id: 'offline', question: '电量不足时还能做什么？', answer: '低于 4% 时 AI 暂时离线。仍可查看统计、手动修改和保存草稿。' },
      { id: 'chat-plan', question: '想把三餐、喝水也排进计划？', answer: '在聊天框里直接告诉宠物你的安排。「大计划」工具适合快速安排运动。' },
    ],
  },
  {
    id: 'exercise', name: '运动计步',
    items: [
      { id: 'finish', question: '怎样结束并保存运动？', answer: '按住「长按结束」1.5 秒，再点「保存记录」。提前松手会取消结束操作。' },
      { id: 'background', question: '锁屏后还能记录运动吗？', answer: '在 Android 应用里开始步行或跑步后，锁屏或切到后台会继续记录。允许通知并开启系统锁屏通知，可查看时长、里程、步数和配速。请勿强行停止应用或从最近任务中划掉。网页端的后台定位和计步可能受限。' },
      { id: 'map', question: '地图空白怎么办？', answer: '点击地图左上角的图层按钮可切换 OpenFreeMap 和 OpenStreetMap。网络不佳时仍可记录定位轨迹。' },
      { id: 'steps', question: '如何开启自动计步？', answer: '在「我的」点「权限与隐私」，开启「自动计步」。加速度计在前台估算步数，锁屏或切到后台会暂停。运动时单独计步。' },
      { id: 'step-history', question: '为什么日常步数不计入任务？', answer: '自动计步只供参考，近 7 天数据保存在本机。请从首页开始步行或跑步并保存，才能累计运动任务和成长值。' },
      { id: 'route', question: '为什么没有里程或路线？', answer: '在「我的 → 权限与隐私」开启「运动定位（GPS）」，允许精确定位。结算时勾选「保存路线到账号」，之后才能在历史记录里查看轨迹。' },
    ],
  },
  {
    id: 'food', name: '饮食喂养',
    items: [
      { id: 'meals', question: '如何记录一餐？', answer: '首页点「食物」，把餐食放在画面中央拍照，确认前能预览或重拍。在「我的 → 权限与隐私」中可开关相机。关闭后仍可从相册选图或手动填写。' },
      { id: 'photo', question: '照片和估算热量会保存吗？', answer: '记录里不保存照片。份量和用油会影响热量估算，请核对后再保存。手动填写只保存你输入的内容。' },
      { id: 'calories', question: '为什么热量是空的？', answer: '手动记录时，份量和热量可选填。改动识别出的食物或份量后需重填该项热量，缺一项就不显示整餐合计。' },
      { id: 'meal-time', question: '用餐时间留空会怎样？', answer: '留空按当前时间记录。饮食计划的每个用餐时段最多计入一餐。' },
      { id: 'share', question: '如何和小鹅分享正餐？', answer: '确认记录前，勾选给宠物一份同款虚拟餐。每个时段只能分享一次正餐，小鹅的舒适饱食度为 40～79。' },
      { id: 'snack', question: '虚拟食物也算饮食打卡吗？', answer: '虚拟食物只喂给宠物，不计入饮食计划。燕麦团、蓝莓粒和南瓜小饼每天补充，先用当日份额，再用背包里的兑换库存。' },
    ],
  },
  {
    id: 'pet', name: '宠物成长',
    items: [
      { id: 'growth', question: '成长值怎么算？', answer: '按北京时间计入运动开始当天。步行和跑步每满 1 分钟得 1 点，当天满 5 分钟再得 10 点，每天最多 30 点。休息不扣分。' },
      { id: 'level', question: '宠物什么时候长大？', answer: '每 50 点升一级。150 点进入青年期，600 点进入成年期。成年后圆环显示本级进度。' },
      { id: 'health', question: '小鹅的健康分怎么变？', answer: '按北京时间每天结算，最多加 7 分或减 10 分。分数仅用于小鹅养成，生病当天的运动不增加成长值。' },
      { id: 'diary', question: '为什么成长日记里的点数变了？', answer: '同一天的运动合并结算，不足一分钟的部分会保留。删除运动记录后会重新计算。' },
      { id: 'gift', question: '加油站的挑战要连续完成吗？', answer: '不用连续，按成长日记自动统计。北京时间每周一更新两项挑战，每月 1 日重置月任务。达标后礼盒会点亮，礼物内容待定。' },
    ],
  },
  {
    id: 'plan', name: '计划任务',
    items: [
      { id: 'kind', question: '周计划和阶段目标怎么选？', answer: '按星期安排任务选「周计划」。如果想在一段时间里累计运动或打卡，选「阶段目标」。' },
      { id: 'dates', question: '阶段目标从哪天开始算？', answer: '起止两天都算，日期范围内已有的记录也会自动累计。' },
      { id: 'edit', question: '运动目标锁定后还能改什么？', answer: '可以修改任务名称，或在跑步和步行之间切换。' },
      { id: 'today', question: '只想添加今天的任务？', answer: '在首页点「增加任务」。普通任务用「完成一项」打卡，运动和饮食任务通过保存记录累计进度。' },
    ],
  },
  {
    id: 'schedule', name: '时间表',
    items: [
      { id: 'slots', question: '时间表为什么还没生效？', answer: '饮食和休息各要有一个时段，运动可选。饮食计划会自动带入，补齐后点「使用时间表」。' },
      { id: 'template', question: '怎么重复使用时间表？', answer: '在「今日安排」里保存时间表，下次从「已保存」选择。只保存手动时段，饮食计划按当天安排带入。' },
      { id: 'smart', question: '智能安排如何选择时间？', answer: '勾选空闲时段，点时间可修改。系统以 5 分钟为单位避开已有安排，确认加入后本机会记住偏好。运动结束仍需保存记录。' },
      { id: 'method', question: '两种运动安排有什么不同？', answer: '智能推荐用动态规划，优先完成目标，再减少次数、兼顾偏好。另一种用贪心算法，先用最长的空档。' },
      { id: 'reminder', question: '为什么没有收到时段提醒？', answer: '在「今日安排」里开启提醒，保持页面打开。系统通知需要授权，切到后台可能延迟。' },
    ],
  },
  {
    id: 'records', name: '记录统计',
    items: [
      { id: 'circles', question: '怎么邀请伙伴一起打卡？', answer: '从记录或集市进入伙伴圈。创建后点邀请，把邀请码发给认识的人。兴趣圈和公益圈可在设置里开启招募，由圈主审核。' },
      { id: 'relay', question: '运动接力如何统计？', answer: '只算入圈后开始并保存的跑步或步行。按北京时间每天累计满 5 分钟计 1 人次，周一重置。共同里程仅累计同意分享的成员的里程，删除记录或退出会重新统计。' },
      { id: 'circlePrivacy', question: '圈内能看到我的哪些信息？', answer: '成员可见昵称、宠物和集体进度。个人打卡与里程默认隐藏，在圈子设置中可单独开启。圈内不展示运动路线、饮食或个人时间表。' },
      { id: 'history', question: '在哪里查看或删除记录？', answer: '点「记录」右上角的「历史记录」筛选运动或饮食。也可从「我的」进入「健康记录管理」。' },
      { id: 'slides', question: '怎么停止统计卡片轮播？', answer: '在「我的」的「权限与隐私」里关闭自动轮播。开启时每 6 秒切换，关闭后仍可左右滑动。' },
      { id: 'trends', question: '如何查看月度或年度趋势？', answer: '在「记录」顶部选「月」或「年」，再切换运动、饮食和成长。未记录的里程或热量不计入合计。' },
    ],
  },
  {
    id: 'my', name: '集市账号',
    items: [
      { id: 'inventory', question: '怎么给宠物换装？', answer: '点首页衣服图标，或从集市和「我的」打开背包。点一件装扮预览，确认后保存。头饰和颈饰可同时佩戴，同部位会替换。星星贴纸可反复贴上和取下。' },
      { id: 'orders', question: '集市订单需要真实付款吗？', answer: '不用。实物订单是教学模拟，可在「我的订单」中查看进度。取消待支付订单会退回冻结的健康币。' },
      { id: 'account', question: '登录账号和昵称有什么区别？', answer: '账号用来登录，昵称用来展示。点「我的」里的「编辑资料」可以改昵称，切换账号后会显示对应的健康记录。' },
      { id: 'theme', question: '换设备后主题会同步吗？', answer: '主题配色按账号保存在本机。换设备后，可在「我的」里重新点选喜欢的配色。' },
    ],
  },
]
