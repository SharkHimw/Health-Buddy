export const campusCircle = {
  name: '电商 1 班',
  weeklyActivities: 18,
  weeklyTarget: 40,
  myActivities: 2,
  mileage: 26.4,
  activeMembers: 12,
  members: [
    { id: 'self', status: '今日已完成', state: 'done', detail: '本周贡献 2 次' },
    { id: 'lin', name: '小林', status: '跑步中', state: 'active', detail: '操场慢跑' },
    { id: 'zhou', name: '阿周', status: '今日已完成', state: 'done', detail: '本周贡献 4 次' },
    { id: 'ning', name: '小宁', status: '待打卡', state: 'pending', detail: '本周贡献 1 次' },
  ],
  activities: [
    { id: 'morning-run', memberId: 'zhou', type: '跑步', distance: 3.2, time: '今天 08:12' },
    { id: 'morning-walk', memberId: 'self', type: '步行', distance: 1.5, time: '今天 07:46' },
    { id: 'evening-walk', memberId: 'ning', type: '步行', distance: 2.1, time: '昨天 19:05' },
  ],
}

export const recommendedCircles = [
  { name: '晚风跑团', members: 18, activity: '活跃', level: 2 },
  { name: '宿舍散步队', members: 6, activity: '较少活跃', level: 1 },
]
