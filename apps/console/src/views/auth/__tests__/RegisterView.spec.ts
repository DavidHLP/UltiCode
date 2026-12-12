import { mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter } from "vue-router";
import { expect, it } from "vitest";
import auth from "@/i18n/locales/en-US/auth";
import RegisterView from "../RegisterView.vue";

it("keeps sign-in and both providers available alongside registration errors", async () => {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/", component: RegisterView }],
  });
  const i18n = createI18n({
    legacy: false,
    locale: "en-US",
    messages: { "en-US": { auth } },
  });
  const wrapper = mount(RegisterView, {
    global: { plugins: [createPinia(), router, i18n] },
  });
  try {
    const form = wrapper.get("form");
    expect(form.attributes("aria-label")).toBe("Create an account");
    expect(form.findAll("input")).toHaveLength(5);
    await form.get('[autocomplete="username"]').setValue("lin");
    const inputs = form.findAll('[autocomplete="new-password"]');
    await inputs[0]!.setValue("a");
    await inputs[1]!.setValue("b");
    await form.trigger("submit");
    expect(form.get('[role="alert"]').text()).toContain(
      "Passwords do not match",
    );
    expect(form.get('a[href="/login"]').text()).toBe("Sign in");
    expect(
      form.findAll('button[type="button"]').map((button) => button.text()),
    ).toEqual(["GitHub", "Google"]);
  } finally {
    wrapper.unmount();
  }
});
