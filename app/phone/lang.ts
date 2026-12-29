// Imported first: the texts follow the page's language. It is the first one of the phone that we have.
const wanted = navigator.languages.map((tag) => tag.split('-')[0]);
document.documentElement.lang = wanted.find((lang) => LANGUAGES.some(({ code }) => code === lang)) ?? 'en';
