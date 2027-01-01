import { mount } from "@vue/test-utils";
import { nextTick } from "vue";
import i18n from "@/i18n";
import { formatDate } from "@/utils/datetime";
import { describe, expect, it, vi } from "vitest";
import ActivityHeatmap from "./ActivityHeatmap.vue";
import SkillRadarChart from "./SkillRadarChart.vue";
import zhPersonal from "@/i18n/locales/zh-CN/personal";
import enPersonal from "@/i18n/locales/en-US/personal";

describe("dashboard chart language", () => {
  it("updates weekdays, activity hints, legend and empty skills when language changes", async () => {
    const originalLocale = i18n.global.locale.value;
    i18n.global.locale.value = "en-US";
    vi.useFakeTimers({ toFake: ["Date"] });
    vi.setSystemTime(new Date(2026, 11, 27, 12)); // Sunday
    const dates = Array.from({ length: 5 }, (_, day) =>
      new Date(2025, 11, 28 + day, 12).toISOString().slice(0, 10),
    );
    const formatters = vi.spyOn(Intl, "DateTimeFormat");
    const titleFormatters = () =>
      formatters.mock.calls.filter(([, options]) => options?.year);
    const heatmap = mount(ActivityHeatmap, {
      props: { data: [] },
      global: { plugins: [i18n] },
    });
    const radar = mount(SkillRadarChart, {
      props: { skills: [] },
      global: { plugins: [i18n] },
    });
    try {
      expect(heatmap.findAll("[title]")).toHaveLength(371);
      expect(titleFormatters()).toHaveLength(1);
      formatters.mockClear();
      await heatmap.setProps({
        data: dates.map((date, level) => ({ date, level })),
      });
      expect(titleFormatters()).toHaveLength(1);
      expect(heatmap.text()).toContain("Sun");
      expect(heatmap.text()).toContain("Less");
      for (const [index, label] of [
        "No activity",
        "1–2 submissions",
        "3–5 submissions",
        "6–9 submissions",
        "10+ submissions",
      ].entries()) {
        expect(heatmap.findAll("[title]")[index]!.attributes("title")).toBe(
          `${formatDate(dates[index], "en-US")}: ${label}`,
        );
      }
      expect(radar.text()).toContain(enPersonal.skills.noSkills);

      formatters.mockClear();
      i18n.global.locale.value = "zh-CN";
      await nextTick();
      expect(titleFormatters()).toHaveLength(1);
      expect(heatmap.text()).toContain("周日");
      expect(heatmap.text()).toContain("少");
      expect(heatmap.text()).toContain("多");
      expect(heatmap.findAll("[title]")[0]!.attributes("title")).toBe(
        `${formatDate(dates[0], "zh-CN")}: 无活动`,
      );
      expect(heatmap.findAll("[title]")[4]!.attributes("title")).toContain(
        "10 次及以上提交",
      );
      expect(radar.text()).toContain(zhPersonal.skills.noSkills);
      expect(radar.text()).not.toContain(enPersonal.skills.noSkills);
    } finally {
      heatmap.unmount();
      radar.unmount();
      formatters.mockRestore();
      vi.useRealTimers();
      i18n.global.locale.value = originalLocale;
    }
  });
});
