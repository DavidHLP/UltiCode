import { flushPromises, shallowMount } from "@vue/test-utils";
import { renderMarkdown } from "@ulticode/markdown-utils";
import { createI18n } from "vue-i18n";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import ForumEditorView from "./ForumEditorView.vue";
import zhForum from "@/i18n/locales/zh-CN/forum";
import enForum from "@/i18n/locales/en-US/forum";
import {
  createForumPost,
  fetchForumPost,
  fetchForumTags,
  fetchForumCommunities,
  updateForumPost,
} from "@/api/forum";

const params: { postId?: string } = {};
vi.mock("vue-router", () => ({
  useRoute: () => ({ params }),
  useRouter: () => ({ back: vi.fn(), push: vi.fn() }),
}));
vi.mock("@/stores/auth", () => ({
  useAuthStore: () => ({ isAuthenticated: true }),
}));
vi.mock("@ulticode/markdown-utils", { spy: true });
vi.mock("@/components/markdown", async () => ({
  MarkdownEdit: { name: "MarkdownEdit", template: "<div />" },
  MarkdownView: (await import("@/components/markdown/MarkdownView.vue"))
    .default,
}));
vi.mock("@/api/forum", () => ({
  fetchForumCommunities: vi.fn(),
  fetchForumTags: vi.fn(),
  fetchForumPost: vi.fn(),
  createForumPost: vi.fn(),
  updateForumPost: vi.fn(),
}));

let viewport: EventTarget & { matches: boolean };
beforeEach(() => {
  viewport = Object.assign(new EventTarget(), { matches: true });
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => viewport),
  );
  params.postId = "post-1";
  vi.clearAllMocks();
  vi.mocked(fetchForumCommunities).mockResolvedValue([]);
  vi.mocked(fetchForumTags).mockResolvedValue([
    { id: "ftag-interview", name: "面试", slug: "interview", usageCount: 1 },
    { id: "ftag-career", name: "求职", slug: "career", usageCount: 1 },
  ]);
  vi.mocked(fetchForumPost).mockResolvedValue({
    id: "post-1",
    title: "Existing post",
    createdAt: "2026-01-01",
    excerpt: "Existing content",
    community: {
      id: "community-1",
      name: "General",
      slug: "general",
      description: "General discussion",
      members: 1,
      online: 1,
    },
    tags: ["ftag-interview", "求职", "unknown-tag"],
  });
  vi.mocked(updateForumPost).mockImplementation(async () =>
    fetchForumPost("post-1"),
  );
});

afterEach(() => {
  vi.unstubAllGlobals();
});

async function setDesktop(matches: boolean) {
  viewport.matches = matches;
  viewport.dispatchEvent(Object.assign(new Event("change"), { matches }));
  await flushPromises();
}

function editorI18n() {
  return createI18n({
    legacy: false,
    locale: "en-US",
    messages: { "en-US": { forum: enForum }, "zh-CN": { forum: zhForum } },
  });
}

function mountEditor(i18n = editorI18n()) {
  return shallowMount(ForumEditorView, {
    global: {
      plugins: [i18n],
      renderStubDefaultSlot: true,
      stubs: {
        Button: { template: "<button><slot /></button>" },
        Separator: true,
        Input: {
          props: ["modelValue"],
          template: `<input :value="modelValue" @input="$emit('update:modelValue', $event.target.value)" />`,
        },
        MarkdownEdit: {
          props: ["modelValue", "defaultValue"],
          template: `<textarea :value="modelValue || defaultValue" @input="$emit('update:modelValue', $event.target.value)" />`,
        },
        MarkdownView: false,
      },
    },
  });
}

describe("forum editor", () => {
  it("only previews the latest sanitized draft while the desktop column is visible", async () => {
    viewport.matches = false;
    const view = mountEditor();
    try {
      await flushPromises();
      const editor = view.get("textarea");
      expect(view.find(".markdown-view").exists()).toBe(false);
      expect(window.matchMedia).toHaveBeenCalledWith("(min-width: 64rem)");
      const draft =
        '**Draft** <img src=x onerror="alert(1)"> [bad](javascript:alert(1))';
      await editor.setValue(draft);
      expect(view.text()).toContain(`${draft.length} / 2000`);
      expect(renderMarkdown).not.toHaveBeenCalled();

      await setDesktop(true);
      const preview = view.get(".markdown-view");
      expect(preview.get("strong").text()).toBe("Draft");
      expect(preview.find("img, a").exists()).toBe(false);

      await setDesktop(false);
      expect(view.find(".markdown-view").exists()).toBe(false);
      expect(editor.element.value).toBe(draft);
      vi.mocked(renderMarkdown).mockClear();
      await editor.setValue("**Revised**");
      expect(renderMarkdown).not.toHaveBeenCalled();
      await setDesktop(true);
      expect(view.get(".markdown-view strong").text()).toBe("Revised");
    } finally {
      view.unmount();
    }
  });

  it("translates the untouched template and keeps the author's draft across language changes", async () => {
    delete params.postId;
    const i18n = editorI18n();
    const view = mountEditor(i18n);
    try {
      await flushPromises();
      const editor = view.get("textarea");
      expect(editor.element.value).toContain("## Context");
      i18n.global.locale.value = "zh-CN";
      await flushPromises();
      expect(editor.element.value).toContain("## 背景");
      expect(view.get(".markdown-view h2").text()).toBe("背景");
      await editor.setValue("我的草稿");
      i18n.global.locale.value = "en-US";
      await flushPromises();
      expect(editor.element.value).toBe("我的草稿");
      await editor.setValue("");
      expect(view.get(".markdown-view").text()).toBe("");
    } finally {
      view.unmount();
    }
  });

  it("opens and updates the complete Markdown including code when a summary exists", async () => {
    const body = "## Examples\n\n```js\nreturn 42\n```";
    const post = { ...(await fetchForumPost("post-1")), body };
    vi.mocked(fetchForumPost).mockResolvedValueOnce(post);
    const view = mountEditor();
    try {
      await flushPromises();
      expect(view.get("textarea").element.value).toBe(body);
      const edited = body.replace("42", "43");
      await view.get("textarea").setValue(edited);
      expect(view.get(".markdown-view code").text()).toBe("return 43");
      await view
        .findAll("button")
        .find((button) => button.text() === enForum.post.updateButton)!
        .trigger("click");
      expect(updateForumPost).toHaveBeenCalledWith(
        "post-1",
        expect.objectContaining({
          body: edited,
          excerpt: edited,
        }),
      );
    } finally {
      view.unmount();
    }
  });

  it("keeps an over-limit draft and enables saving at 2000 UTF-16 units", async () => {
    const i18n = editorI18n();
    const view = mountEditor(i18n);
    try {
      await flushPromises();
      const editor = view.get("textarea");
      const save = view
        .findAll("button")
        .find((button) => button.text() === enForum.post.updateButton)!;
      const limit = "a".repeat(1998) + "🙂";
      await editor.setValue(limit + "b");
      await save.trigger("click");
      expect(updateForumPost).not.toHaveBeenCalled();
      expect(save.element.disabled).toBe(true);
      expect(view.text()).toContain("2001 / 2000");
      expect(view.get('[role="alert"]').text()).toContain("2000");
      i18n.global.locale.value = "zh-CN";
      await flushPromises();
      expect(view.get('[role="alert"]').text()).toContain("正文");
      expect(editor.element.value).toBe(limit + "b");
      expect(view.get(".markdown-view").text()).toBe(limit + "b");

      await editor.setValue(" " + limit + " ");
      expect(save.element.disabled).toBe(false);
      expect(editor.element.value).toBe(" " + limit + " ");

      await editor.setValue(limit);
      expect(view.text()).toContain("2000 / 2000");
      expect(view.find('[role="alert"]').exists()).toBe(false);
      expect(save.element.disabled).toBe(false);
      await save.trigger("click");
      expect(updateForumPost).toHaveBeenCalledWith(
        "post-1",
        expect.objectContaining({ body: limit, excerpt: limit }),
      );
    } finally {
      view.unmount();
    }
  });

  it("publishes after removing incidental whitespace but never drops code indentation", async () => {
    viewport.matches = false;
    delete params.postId;
    const post = await fetchForumPost("post-1");
    vi.mocked(fetchForumCommunities).mockResolvedValue([post.community!]);
    vi.mocked(createForumPost).mockResolvedValue(post);
    const view = mountEditor();
    try {
      await flushPromises();
      await view.get("input").setValue("Examples");
      const editor = view.get("textarea");
      const publish = view
        .findAll("button")
        .find((button) => button.text() === enForum.post.publishButton)!;
      const code = "    " + "x".repeat(1996);
      await editor.setValue(code + "x");
      await publish.trigger("click");
      expect(createForumPost).not.toHaveBeenCalled();
      expect(editor.element.value).toBe(code + "x");

      await editor.setValue("\n" + code + "  \n");
      expect(publish.element.disabled).toBe(false);
      await publish.trigger("click");
      expect(createForumPost).toHaveBeenCalledWith(
        expect.objectContaining({ body: code, excerpt: code }),
      );
    } finally {
      view.unmount();
    }
  });

  it("shows names and selected state for both stored IDs and names", async () => {
    const view = mountEditor();
    try {
      await flushPromises();
      const tag = view
        .findAll("button")
        .find((button) => button.text() === "面试")!;
      expect(tag.attributes("aria-pressed")).toBe("true");
      expect(view.find('[aria-label="Remove tag 面试"]').exists()).toBe(true);
      expect(view.find('[aria-label="Remove tag 求职"]').exists()).toBe(true);
      expect(view.find('[aria-label="Remove tag unknown-tag"]').exists()).toBe(
        true,
      );
      await tag.trigger("click");
      expect(tag.attributes("aria-pressed")).toBe("false");
      expect(view.find('[aria-label="Remove tag 面试"]').exists()).toBe(false);
      expect(updateForumPost).not.toHaveBeenCalled();
    } finally {
      view.unmount();
    }
  });

  it("preserves stored tag values and content in the existing update payload", async () => {
    const view = mountEditor();
    try {
      await flushPromises();
      await view
        .findAll("button")
        .find((button) => button.text() === enForum.post.updateButton)!
        .trigger("click");
      await flushPromises();
      expect(updateForumPost).toHaveBeenCalledWith(
        "post-1",
        expect.objectContaining({
          tags: ["ftag-interview", "求职", "unknown-tag"],
          excerpt: "Existing content",
          body: "Existing content",
        }),
      );
    } finally {
      view.unmount();
    }
  });
});
