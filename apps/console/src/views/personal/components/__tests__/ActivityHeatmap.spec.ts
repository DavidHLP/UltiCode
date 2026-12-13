import source from "../ActivityHeatmap.vue?raw";
import { expect, it, vi } from "vitest";

import { mount } from "@vue/test-utils";
import { createI18n } from "vue-i18n";
import personal from "@/i18n/locales/en-US/personal";
import common from "@/i18n/locales/en-US/common";
import ActivityHeatmap from "../ActivityHeatmap.vue";

it("keeps zero-activity cells and legend visible on light card surfaces", () => {
  expect(
    source.match(
      /bg-\[color-mix\(in_oklch,var\(--card\)_85%,var\(--foreground\)\)\]/g,
    ),
  ).toHaveLength(2);
  expect(source).not.toContain("var(--card)_60%,var(--muted)");
});

it("ends the keyboard-accessible year on today and describes the latest submission level", () => {
  vi.useFakeTimers();
  vi.setSystemTime(new Date(2026, 0, 2, 0, 15));
  const i18n = createI18n({
    legacy: false,
    locale: "en-US",
    messages: { "en-US": { personal, common } },
  });
  const wrapper = mount(ActivityHeatmap, {
    props: { data: [{ date: "2026-01-02", level: 4 }] },
    global: { plugins: [i18n] },
  });
  try {
    const calendar = wrapper.find('[role="region"][tabindex="0"]');
    expect(calendar.exists()).toBe(true);
    expect(calendar.text()).toContain("Sun");
    expect(calendar.text()).toContain("Sat");
    const days = calendar.findAll("time");
    expect(days).toHaveLength(365);
    expect(days[0]?.attributes("datetime")).toBe("2025-01-03");
    expect(days.at(-1)?.attributes("datetime")).toBe("2026-01-02");
    expect(days.at(-1)?.attributes("aria-label")).toContain("10+ submissions");
  } finally {
    wrapper.unmount();
    vi.useRealTimers();
  }
});
