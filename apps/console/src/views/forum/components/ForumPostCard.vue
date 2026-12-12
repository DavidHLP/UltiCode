<script setup lang="ts">
import { useAuthStore } from "@/stores/auth";
import type { ForumFlairType, ForumPost } from "@/types/forum";
import {
  Avatar,
  AvatarFallback,
  AvatarImage,
} from "@ulticode/design-system/ui/avatar";
import { Badge } from "@ulticode/design-system/ui/badge";

import { AspectRatio } from "@ulticode/design-system/ui/aspect-ratio";
import {
  Link as LinkIcon,
  Ellipsis,
  MessageSquare,
  Bookmark,
  BookmarkCheck,
  ThumbsUp,
  ThumbsDown,
  Share2,
} from "@lucide/vue";
import { Button } from "@ulticode/design-system/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
  DropdownMenuSeparator,
} from "@ulticode/design-system/ui/dropdown-menu";
import { computed, ref, watch } from "vue";
import { useAvatar } from "@/composables/useAvatar";
import { RouterLink, useRouter } from "vue-router";
import { renderMarkdown } from "@ulticode/markdown-utils";
import { resolveUserVote, resolveVoteCounts } from "@/utils/vote";
import { toast } from "vue-sonner";
import { toggleBookmark, BookmarkType } from "@/api/bookmark";
import { recordForumShare } from "@/api/forum";
import { useI18n } from "vue-i18n";

const props = defineProps<{
  post: ForumPost;
}>();

const { t, locale } = useI18n();

const localStats = ref({
  ...(props.post.stats || {
    comments: props.post.commentCount ?? 0,
    likes: 0,
    dislikes: 0,
    saves: 0,
    shares: 0,
    views: 0,
  }),
});
watch(
  () => props.post.stats,
  (newStats) => {
    if (newStats) {
      localStats.value = { ...newStats };
    }
  },
  { deep: true },
);

const router = useRouter();
const emit = defineEmits<{
  (e: "vote", postId: string, type: 1 | -1): void;
  (e: "save", postId: string, isSaved: boolean): void;
}>();

const flairClasses: Record<ForumFlairType, string> = {
  announcement:
    "bg-status-warning-surface text-foreground border border-status-warning-mark",
  discussion:
    "bg-status-info-surface text-foreground border border-status-info-mark",
  showcase:
    "bg-status-special-surface text-foreground border border-status-special-mark",
  question:
    "bg-status-success-surface text-foreground border border-status-success-mark",
  hiring:
    "bg-status-warning-surface text-foreground border border-status-warning-mark",
};

const userInitials = computed(() => {
  if (!props.post.author?.username) {
    return "?";
  }
  const parts = props.post.author.username.split(/[\s_-]/);
  return parts
    .map((part: string) => part.charAt(0).toUpperCase())
    .join("")
    .slice(0, 2);
});

const { normalizedAvatar } = useAvatar(
  computed(() => props.post.author?.username),
  computed(() => props.post.author?.avatar),
);

const createdAgo = computed(() => formatRelativeTime(props.post.createdAt));

type PostMediaItem = {
  kind?: string;
  ratio?: number;
  src?: string;
  alt?: string;
  caption?: string;
  thumbnail?: string;
  title?: string;
  domain?: string;
  description?: string;
  url?: string;
  body?: string;
  markdown?: string;
  controls?: boolean;
  autoplay?: boolean;
  poster?: string;
  duration?: string;
  question?: string;
  options?: Array<{ id: string; label: string; votes: number }>;
  totalVotes?: number;
  closesAt?: string;
};

const media = computed(() => {
  const m = props.post.media as unknown as
    PostMediaItem | Array<PostMediaItem> | undefined;

  if (Array.isArray(m)) {
    return m.find((item) => item.kind === "image" || item.kind === "video");
  }
  return m;
});

const commentsDisplay = computed(() =>
  formatCount(localStats.value.comments ?? props.post.commentCount ?? 0),
);

const savesDisplay = computed(() => formatCount(localStats.value.saves ?? 0));

const userVote = computed(() =>
  resolveUserVote(props.post.userVote, props.post.voteState),
);

const voteCounts = computed(() =>
  resolveVoteCounts(undefined, undefined, localStats.value),
);

function formatCount(value: number) {
  if (value >= 1000) {
    return `${(value / 1000).toFixed(1).replace(/\.0$/, "")}k`;
  }
  return value.toString();
}

const relativeTimeFormatter = computed(
  () =>
    new Intl.RelativeTimeFormat(locale.value, {
      numeric: "auto",
    }),
);

function formatRelativeTime(value: string) {
  const date = new Date(value);
  const diffMs = date.getTime() - Date.now();
  const ranges: [Intl.RelativeTimeFormatUnit, number][] = [
    ["year", 1000 * 60 * 60 * 24 * 365],
    ["month", 1000 * 60 * 60 * 24 * 30],
    ["week", 1000 * 60 * 60 * 24 * 7],
    ["day", 1000 * 60 * 60 * 24],
    ["hour", 1000 * 60 * 60],
    ["minute", 1000 * 60],
  ];

  for (const [unit, amountMs] of ranges) {
    const delta = diffMs / amountMs;
    if (Math.abs(delta) >= 1) {
      return relativeTimeFormatter.value.format(Math.round(delta), unit);
    }
  }

  return t("common.time.now");
}

function handleCommentClick() {
  router.push({ name: "forum-thread", params: { postId: props.post.id } });
}

async function handleShare() {
  const url = `${window.location.origin}/forum/detailed/${props.post.id}`;
  try {
    await navigator.clipboard.writeText(url);
    await recordForumShare(props.post.id);
    localStats.value.shares = (localStats.value.shares || 0) + 1;
    toast.success(t("forum.messages.linkCopied"));
  } catch (error) {
    console.error("Failed to copy link", error);
    toast.error(t("forum.messages.copyFailed"));
  }
}

async function handleSave() {
  if (!useAuthStore().isAuthenticated) {
    toast.error(t("forum.messages.loginToSave"));
    return;
  }
  try {
    const res = await toggleBookmark(BookmarkType.FORUM_POST, props.post.id);
    emit("save", props.post.id, res.isFavorited);
    localStats.value.saves = Math.max(
      0,
      (localStats.value.saves || 0) + (res.isFavorited ? 1 : -1),
    );
    toast.success(
      res.isFavorited ? t("forum.messages.saved") : t("forum.messages.unsaved"),
    );
  } catch (error) {
    console.error("Failed to toggle save", error);
    toast.error(t("forum.messages.saveFailed"));
  }
}

function handleCardClick(event: MouseEvent) {
  // If the user is selecting text, ignore navigation
  const selection = window.getSelection();
  if (selection && selection.toString()) {
    return;
  }

  const target = event.target as HTMLElement;

  // Do not navigate if user clicked on any interactive element
  if (
    target.closest(
      "a, button, [role='button'], input, select, textarea, video, audio",
    )
  ) {
    return;
  }

  router.push({ name: "forum-thread", params: { postId: props.post.id } });
}
</script>

<template>
  <article
    class="cursor-pointer px-3 py-3 sm:px-5 sm:py-4 hover:bg-muted/40 [overflow-wrap:anywhere]"
    @click="handleCardClick"
  >
    <div class="flex items-start gap-2 sm:gap-4">
      <div class="min-w-0 flex-1 space-y-1.5">
        <h2 class="text-base font-semibold leading-snug text-foreground">
          <RouterLink
            :to="{ name: 'forum-thread', params: { postId: post.id } }"
            class="rounded-sm hover:text-primary hover:underline focus-visible:ring-2 focus-visible:ring-ring"
            >{{ post.title }}</RouterLink
          >
        </h2>
        <!-- Text Content / Excerpt -->
        <div
          v-if="
            post.excerpt &&
            !(media?.kind === 'image' || media?.kind === 'video')
          "
          class="markdown-view"
        >
          <div
            class="text-sm leading-5 text-muted-foreground max-h-[3lh] overflow-hidden typeset typeset-docs prose-p:my-0 prose-headings:my-0 prose-ul:my-0 prose-ol:my-0 max-w-none"
            v-html="renderMarkdown(post.excerpt)"
          ></div>
        </div>

        <!-- Media -->
        <div
          v-if="media"
          class="mt-2 overflow-hidden rounded-lg border border-input bg-muted/50"
        >
          <AspectRatio
            v-if="media.kind === 'image'"
            :ratio="media.ratio ?? 16 / 9"
            class="w-full"
          >
            <img
              :src="media.src"
              :alt="media.alt ?? post.title"
              class="h-full w-full object-contain bg-background/5"
            />
          </AspectRatio>

          <div
            v-else-if="media.kind === 'link'"
            class="flex h-24 w-full overflow-hidden bg-background"
          >
            <div
              class="flex-1 p-3 flex flex-col justify-between overflow-hidden"
            >
              <div class="text-sm font-medium truncate">
                {{ media.title ?? media.url }}
              </div>
              <div class="text-xs text-muted-foreground truncate">
                {{ media.description }}
              </div>
              <div class="flex items-center gap-1 text-xs text-primary">
                <LinkIcon class="w-3 h-3" />
                {{ media.domain }}
              </div>
            </div>
            <div v-if="media.thumbnail" class="w-32 h-full bg-muted">
              <img :src="media.thumbnail" class="w-full h-full object-cover" />
            </div>
          </div>

          <div v-else-if="media.kind === 'video'" class="bg-background">
            <AspectRatio :ratio="16 / 9">
              <video
                :src="media.src"
                class="h-full w-full"
                :poster="media.thumbnail"
                controls
                playsinline
              />
            </AspectRatio>
          </div>

          <div
            v-else-if="
              media.kind === 'text' || (media.markdown && media.markdown.length)
            "
            class="markdown-view"
          >
            <div
              class="typeset typeset-docs max-w-none max-h-[3lh] overflow-hidden text-sm leading-5"
              v-html="renderMarkdown(media.markdown || media.body || '')"
            ></div>
          </div>
        </div>

        <footer
          class="flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-muted-foreground"
        >
          <Avatar class="size-5 shrink-0">
            <AvatarImage
              :src="post.community?.icon || normalizedAvatar"
              alt=""
            />
            <AvatarFallback>{{
              post.community?.icon
                ? post.community.name.charAt(0).toUpperCase()
                : userInitials
            }}</AvatarFallback>
          </Avatar>
          <span v-if="post.community" class="font-medium text-foreground">{{
            post.community.name
          }}</span>
          <span>{{ post.author?.username || "?" }}</span>
          <time :datetime="post.createdAt" class="whitespace-nowrap">{{
            createdAgo
          }}</time>
          <Badge
            v-if="post.flair"
            variant="secondary"
            :class="[
              'max-w-full truncate text-xs',
              flairClasses[post.flair.type],
            ]"
          >
            {{ post.flair.text }}
          </Badge>
        </footer>
      </div>
      <div class="flex shrink-0 items-center gap-1">
        <Button
          variant="ghost"
          size="sm"
          class="min-w-14 gap-1.5 px-2 tabular-nums"
          :aria-label="t('forum.comments.count', { count: commentsDisplay })"
          @click="handleCommentClick"
        >
          <MessageSquare aria-hidden="true" />{{ commentsDisplay }}
        </Button>
        <DropdownMenu>
          <DropdownMenuTrigger as-child>
            <Button
              variant="ghost"
              size="icon"
              class="size-8 text-muted-foreground"
              :aria-label="t('forum.actions.more')"
            >
              <Ellipsis aria-hidden="true" />
            </Button>
          </DropdownMenuTrigger>
          <DropdownMenuContent align="end" class="w-44">
            <DropdownMenuItem @select="emit('vote', post.id, 1)">
              <ThumbsUp
                :class="{ 'fill-primary text-primary': userVote === 1 }"
              />
              {{ t("forum.actions.upvote") }}
              <span class="ml-auto tabular-nums">{{
                formatCount(voteCounts.likes)
              }}</span>
            </DropdownMenuItem>
            <DropdownMenuItem @select="emit('vote', post.id, -1)">
              <ThumbsDown
                :class="{ 'fill-primary text-primary': userVote === -1 }"
              />
              {{ t("forum.actions.downvote") }}
              <span class="ml-auto tabular-nums">{{
                formatCount(voteCounts.dislikes)
              }}</span>
            </DropdownMenuItem>
            <DropdownMenuSeparator />
            <DropdownMenuItem @select="handleSave">
              <BookmarkCheck v-if="post.isSaved" /><Bookmark v-else />
              {{
                post.isSaved
                  ? t("forum.actions.unsave")
                  : t("forum.actions.save")
              }}
              <span class="ml-auto tabular-nums">{{ savesDisplay }}</span>
            </DropdownMenuItem>
            <DropdownMenuItem @select="handleShare">
              <Share2 />{{ t("forum.actions.share") }}
            </DropdownMenuItem>
          </DropdownMenuContent>
        </DropdownMenu>
      </div>
    </div>
  </article>
</template>
