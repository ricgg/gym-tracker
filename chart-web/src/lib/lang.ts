/** The app's language, set once when the page loads. */
let english = false;
export const setLang = (lang: "es" | "en") => {
  english = lang === "en";
};
export const t = (es: string, en: string): string => (english ? en : es);
export const locale = (): string => (english ? "en-GB" : "es-ES");
