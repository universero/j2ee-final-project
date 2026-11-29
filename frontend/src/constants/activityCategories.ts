// 与 backend/database/activity-detail.sql 的固定分类 ID 保持一致。
export const activityCategories = [
  {
    "id": 100,
    "name": "交流体验",
    "children": [
      {
        "id": 101,
        "name": "讲座"
      },
      {
        "id": 102,
        "name": "嘉宾见面会"
      },
      {
        "id": 103,
        "name": "主创交流"
      },
      {
        "id": 104,
        "name": "文艺体验"
      }
    ]
  },
  {
    "id": 200,
    "name": "竞赛",
    "children": [
      {
        "id": 201,
        "name": "学科竞赛"
      },
      {
        "id": 202,
        "name": "体育竞赛"
      },
      {
        "id": 203,
        "name": "文艺竞赛"
      }
    ]
  },
  {
    "id": 300,
    "name": "实践服务",
    "children": [
      {
        "id": 301,
        "name": "志愿服务"
      },
      {
        "id": 302,
        "name": "社会实践"
      }
    ]
  },
  {
    "id": 400,
    "name": "校内兼职",
    "children": [
      {
        "id": 401,
        "name": "勤工助学"
      },
      {
        "id": 402,
        "name": "临时活动协助"
      }
    ]
  }
] as const
