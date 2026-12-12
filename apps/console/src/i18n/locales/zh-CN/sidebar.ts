export default {
  navigation: "主导航",
  agent: "Agent",
  // Forum sidebar
  forum: {
    platform: "社区",
    home: "首页",
    popular: "热门",
    explore: "探索",
    allPosts: "全部帖子",
    mySpace: "我的空间",
    myPosts: "我的帖子",
    savedPosts: "已保存",
    categories: "分类",
    interviewExperience: "面试经验",
    career: "职业发展",
    compensation: "薪资待遇",
    technology: "技术讨论",
    resources: "资源",
    guidelines: "社区指南",
    feedback: "反馈",
  },

  // Problem sidebar
  problem: {
    problemSet: "题库",
    allProblems: "全部题目",
    allTopics: "所有主题",
    algorithms: "算法",
    database: "数据库",
    shell: "Shell",
    concurrency: "并发",
  },

  // Contest sidebar
  contest: {
    contestSection: "比赛",
    contestHome: "比赛首页",
    pastContests: "历史比赛",
    myContests: "我的比赛",
    ranking: "排行榜",
    globalRanking: "全球排名",
    localRanking: "本地排名",
  },

  // Personal sidebar
  personal: {
    center: "个人中心",
    overview: "学习概览",
    account: "账户",
    profile: "个人资料",
    accountSettings: "账户设置",
    accountSettingsGeneral: "常规",
    accountSettingsSecurity: "安全",
    accountSettingsNotifications: "通知偏好",
    activity: "活动",
    submissions: "提交记录",
    agent: "Agent 工作区",
    solutions: "题解",
    problemLists: "题单",
    forumPosts: "论坛帖子",
    bookmarks: "收藏夹",
    notifications: "通知",
    logout: "退出登录",
    premiumMember: "会员",
  },

  // User menu
  userMenu: {
    profile: "个人资料",
    settings: "设置",
    help: "帮助",
    logout: "退出登录",
  },

  // Problem lists in sidebar
  problemLists: {
    newList: "新建题单",
    newCategory: "新建分类",
    myLists: "我的题单",
    savedLists: "已保存的题单",
    featured: "精选题单",
    createCategory: "创建新分类",
    renameCategory: "重命名分类",
    deleteCategory: "删除分类",
    categoryName: "分类名称",
    categoryNamePlaceholder: "例如：面试准备",
    deleteCategoryConfirm:
      "确定要删除分类“{name}”吗？该分类下的题单将被移回“已保存的题单”。",
  },
} as const;
