import type { ForumPost, ForumThread, ForumPostMedia } from "@/types/forum";

export function postContent(
  post: ForumPost & Pick<ForumThread, "body">,
): string {
  if (typeof post.body === "string" && post.body.trim()) return post.body;
  if (typeof post.excerpt === "string" && post.excerpt.trim())
    return post.excerpt;

  if (!post.media) return "";
  const media: ForumPostMedia[] = Array.isArray(post.media)
    ? post.media
    : [post.media];
  const text = media.find((item) => item?.type === "text");
  return (
    [text?.markdown, text?.body].find(
      (value) => typeof value === "string" && value.trim(),
    ) ?? ""
  );
}
