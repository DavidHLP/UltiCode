import { mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import { createI18n } from "vue-i18n";
import { afterEach, expect, it, vi } from "vitest";
import CodeView from "../CodeView.vue";
import problem from "@/i18n/locales/en-US/problem";

afterEach(() => { vi.unstubAllGlobals(); localStorage.clear(); });

it("keeps language and wrapping available while secondary tools can be folded away", async () => {
  vi.stubGlobal("matchMedia", (media: string) => ({ media, matches: false, addEventListener: vi.fn(), removeEventListener: vi.fn() }));
  const wrapper = mount(CodeView, {
    attachTo: document.body,
    props: { languages: [], starterNotes: [], problemKey: "two-sum" },
    global: {
      plugins: [
        createPinia(),
        createI18n({ legacy: false, locale: "en", messages: { en: { problem } } }),
      ],
      stubs: { CodeEditor: true, EditorToolbar: true },
    },
  });
  try {
    const toggle = wrapper.get("button[aria-controls='editor-tools']");
    expect(toggle.attributes("aria-expanded")).toBe("false");
    await toggle.trigger("click");
    expect(wrapper.get("#editor-tools").isVisible()).toBe(true);
    await toggle.trigger("click");
    expect(wrapper.get("#editor-tools").isVisible()).toBe(false);
    expect(wrapper.get(`button[aria-label="${problem.layout.selectLanguage}"]`).isVisible()).toBe(true);
    const wrap = wrapper.get(`button[aria-label="${problem.layout.toggleWordWrap}"]`);
    const previous = wrap.attributes("aria-pressed");
    await wrap.trigger("click");
    expect(wrap.attributes("aria-pressed")).not.toBe(previous);
  } finally {
    wrapper.unmount();
  }
});
