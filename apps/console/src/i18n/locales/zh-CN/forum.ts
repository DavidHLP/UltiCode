export default {
  // Forum list
  list: {
    title: "论坛",
    newPost: "发帖",
    trending: "热门话题",
    latest: "最新帖子",
    noPosts: "暂无帖子",
    loadFailed: "加载帖子失败，请重试。",
    communitiesLoadFailed: "加载社区分类失败。",
    loadMore: "加载更多",
    searchPlaceholder: "搜索帖子或标签...",
    sort: "排序",
  },

  // Post
  post: {
    title: "标题",
    titlePlaceholder: "帖子标题",
    content: "内容",
    contentPlaceholder: "分享你的想法...",
    category: "分类",
    selectCategory: "选择分类",
    community: "社区",
    communityPlaceholder: "选择社区",
    tags: "标签",
    addTags: "添加标签",
    publish: "发布",
    publishButton: "发布",
    updateButton: "更新",
    saveDraft: "保存草稿",
    preview: "预览",
    edit: "编辑",
    editPost: "编辑帖子",
    createPost: "发布帖子",
    delete: "删除",
    share: "分享",
    report: "举报",
    pin: "置顶",
    pinned: "已置顶",
    unpin: "取消置顶",
    lock: "锁定",
    locked: "已锁定",
    unlock: "解锁",
    customLabel: "自定义标签",
    selectTags: "选择帖子标签",
    removeTag: "移除标签 {tag}",
    template: `## 背景

简要说明问题背景。

## 尝试过程

- 你试过哪些方法？
- 得到了什么结果？

## 问题

你希望大家帮忙解决什么问题？
`,
    bodyCount: "正文 {count} / {limit}",
    bodyTooLong:
      "当前正文栏最多可保存 {limit} 个字符，部分表情按两个字符计算。请缩短正文后再保存。",
    editorMarkdown: "编辑器 (Markdown)",
    livePreview: "实时预览",
    untitled: "无标题帖子",
    flair: "分类标签",
    flairPlaceholder: "选择标签",
    postedBy: "发布者",
    deleteDialog: {
      title: "删除帖子？",
      description: "此操作无法撤销。",
      confirm: "删除",
      cancel: "取消",
    },
    poll: {
      title: "社区投票",
      votes: "票",
      closes: "截止于",
    },
  },

  // Flairs
  flairs: {
    discussion: "讨论",
    question: "提问",
    announcement: "公告",
    showcase: "作品展示",
    hiring: "招聘",
  },

  author: {
    op: "楼主",
  },

  // Comments
  comments: {
    title: "评论",
    count: "{count} 条评论",
    noComments: "暂无评论",
    placeholder: "有什么想法？",
    reply: "回复",
    replyTo: "回复 @{username}",
    edit: "编辑",
    delete: "删除",
    loadMore: "加载更多评论",
    loadReplies: "加载 {count} 条回复",
    replies: "条回复",
    submit: "评论",
    submitFailed: "评论发表失败。",
    collapsed: "（已折叠）",
    edited: "已编辑",
    joinConversation: "加入讨论...",
    threadLocked: "帖子已锁定",
    beFirst: "分享你的观点，开启讨论！",
    silence: "此时无声胜有声",
    noCommentsDesc: "这里还没有评论。为什么不成为第一个开启对话的人呢？",
    loading: "加载评论中...",
    failedToLoad: "加载帖子失败。",
    deleteDialog: {
      title: "删除评论",
      description: "确定要删除吗？此操作无法撤销。",
      confirm: "永久删除",
      cancel: "取消",
    },
  },

  // Sidebar
  sidebar: {
    aboutCommunity: "关于社区",
    aboutCommunityPrefix: "关于",
    welcome: "欢迎来到论坛！浏览所有帖子或从侧边栏选择一个分类。",
    members: "成员",
    online: "在线",
    postsToday: "今日帖子",
    postsWeek: "本周帖子",
    communityRules: "社区规则",
    resources: "相关资源",
    toc: "文章大纲",
  },

  // Categories
  categories: {
    all: "全部",
    interviewExperience: "面试经验",
    interviewExperienceDesc: "分享和讨论技术面试经历",
    career: "职业发展",
    careerDesc: "职业规划、求职技巧和行业洞察",
    compensation: "薪资待遇",
    compensationDesc: "薪资讨论、谈判技巧和福利比较",
    technology: "技术讨论",
    technologyDesc: "编程语言、框架和技术趋势",
    general: "综合讨论",
    generalDesc: "其他话题讨论",
  },

  // Sorting
  sort: {
    hot: "热门",
    new: "最新",
    top: "精华",
    controversial: "争议",
  },

  // Actions
  actions: {
    more: "更多操作",
    upvote: "赞同",
    downvote: "反对",
    save: "收藏",
    unsave: "取消收藏",
    share: "分享",
    copyLink: "复制链接",
    report: "举报",
    back: "返回",
  },

  // Feedback
  feedback: {
    title: "反馈与支持",
    description:
      "通过分享您的反馈、报告错误或建议新功能，帮助我们改进 UltiCode。",
    submitTitle: "提交反馈",
    type: "反馈类型 *",
    typePlaceholder: "选择反馈类型",
    subject: "主题 *",
    subjectPlaceholder: "简要描述您的反馈",
    content: "描述 *",
    contentPlaceholder: "请尽可能提供详细信息...",
    bugHint: "对于错误报告，请包含重现问题的步骤。",
    submitting: "正在提交...",
    submitButton: "提交反馈",
    quickLinks: "快速链接",
    communityGuidelines: "社区指南",
    readRules: "阅读我们的社区规则",
    forumHome: "论坛首页",
    backToDiscussions: "返回讨论列表",
    commonIssues: "常见问题",
    issue1Title: "无法提交代码？",
    issue1Desc: "检查您的代码语法并尝试刷新页面。",
    issue2Title: "登录问题？",
    issue2Desc: "尝试清除浏览器缓存或重置密码。",
    issue3Title: "缺少功能？",
    issue3Desc: "使用表单提交功能建议！",
    types: {
      bug: "Bug 报告",
      feature: "功能建议",
      improvement: "改进建议",
      content: "内容问题",
      other: "其他",
    },
    success: "反馈已提交。谢谢！",
    error: "提交反馈失败。请重试。",
    unavailable: "反馈提交功能尚未接入，内容未发送。",
    fillRequired: "请填写所有必填字段。",
  },

  // Guidelines
  guidelines: {
    title: "社区指南",
    subtitle: "请阅读并遵守这些指南，以保持我们的社区友好且高效。",
    rules: {
      r1: {
        title: "1. 尊重他人，保持专业",
        content:
          "尊重所有社区成员。严禁人身攻击、骚扰、歧视或仇恨言论。请记住，每个用户名背后都是一个真实的人，理应得到礼貌和体谅。",
      },
      r2: {
        title: "2. 保持话题相关",
        content:
          "确保讨论与您发帖的分类或社区相关。面试经验属于“面经”，职业建议属于“职业发展”等。不相关帖子可能会被移动或删除，以保持社区整洁和可搜索性。",
      },
      r3: {
        title: "3. 严禁垃圾信息或自我推广",
        content:
          "不要发布重复内容、广告或过度的自我推广。可以在相关时分享您的项目或内容，但不要骚扰社区。不允许发布联盟链接和商业招揽信息。",
      },
      r4: {
        title: "4. 保护隐私",
        content:
          "未经同意，不要分享个人信息（您自己或他人的），如电话号码、地址或私信。在讨论面试或公司时，您可以分享经历，但请避免提及特定面试官的姓名或泄露机密信息。",
      },
      r5: {
        title: "5. 使用得体的语言",
        content:
          "保持语言专业且得体。严禁过度使用脏话、发布成人内容或不当玩笑。在所有互动中使用清晰、建设性的沟通方式。",
      },
      r6: {
        title: "6. 尊重知识产权",
        content:
          "分享他人的代码、方案或想法时，请务必提供适当的署名。严禁剽窃。如果您在他人工作的基础上进行创作，请注明并说明您的贡献。",
      },
      r7: {
        title: "7. 妥善报告问题",
        content:
          "如果您看到违反这些指南的内容，请使用举报功能，而不是参与争吵。管理团队将审查所有举报并采取适当行动。",
      },
      r8: {
        title: "8. 仅限建设性反馈",
        content:
          "在对代码或方案提供反馈时，请保持建设性和帮助性。关注工作本身，而非个人。如果您不同意某人的看法，请礼貌地说明原因并保持开放的讨论心态。",
      },
      enforcement: {
        title: "执行",
        content:
          "违反这些指南可能会根据严重程度和频率导致警告、临时停封或永久封禁。管理团队对所有执行决定拥有最终裁量权。",
      },
    },
    questionsTitle: "对这些指南有疑问？",
    questionsDesc:
      "如果您对这些指南有疑问或疑虑，请访问我们的反馈页面或联系管理团队。",
  },

  // Messages
  messages: {
    postCreated: "帖子发布成功",
    postUpdated: "帖子更新成功",
    postDeleted: "帖子已删除",
    commentAdded: "评论成功",
    commentDeleted: "评论已删除",
    saved: "已收藏帖子",
    unsaved: "已取消收藏帖子",
    linkCopied: "链接已复制到剪贴板",
    copyFailed: "复制链接失败",
    reportSubmitted: "举报已提交",
    postNotFound: "未找到帖子。",
    loginToPublish: "请登录以发布。",
    loginToComment: "请登录以评论。",
    loginToVote: "请登录以投票。",
    loginToEdit: "请登录以编辑评论。",
    loginToDelete: "请登录以删除评论。",
    loginToSave: "请登录以收藏帖子。",
    loginToCreate: "请登录以发帖。",
    fillRequired: "请填写标题、内容和社区。",
    saveFailed: "保存帖子失败。",
    loadFailed: "加载编辑器数据失败",
    voteFailed: "投票失败。",
    commentEditFailed: "编辑评论失败。",
    commentDeleteFailed: "删除评论失败。",
    deleteFailed: "删除帖子失败。",
  },
} as const;
