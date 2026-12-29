/** The basic colours with the key of their name in site.json. The launcher offers the same (gui/components/ColourButton.java). */
export const basics = [
  ['red', '#e02b2b'],
  ['orange', '#f57900'],
  ['yellow', '#f2b600'],
  ['green', '#1f9d45'],
  ['teal', '#0fa796'],
  ['lightBlue', '#1aa7ec'],
  ['blue', '#2563eb'],
  ['purple', '#7c3aed'],
  ['pink', '#e0389a'],
  ['brown', '#8b5a2b'],
  ['white', '#f0f0f0'],
  ['black', '#262626'],
] as const;

/** The launcher's themes with the colours of their logo, the block's first. They come from the .properties files of the themes. */
export const themes: [name: string, file: string, block: string, cubes: string][] = [
  ['ATLauncher', 'ATLauncher', '#89c236', '#767676'],
  ['Arc Orange', 'ArcOrange', '#f57900', '#f0f0f0'],
  ['Monokai Pro', 'MonokaiPro', '#ffd866', '#727072'],
  ['Dracula', 'DraculaContrast', '#ff79c5', '#6272a4'],
  ['Hiberbee', 'HiberbeeDark', '#faaa1f', '#5a5a5a'],
  ['Vuesion', 'Vuesion', '#216fe0', '#434e5b'],
  ['Material Palenight', 'MaterialPalenightContrast', '#ab47bc', '#4e5473'],
  ['Cyan Light', 'CyanLight', '#28a4c3', '#f0f0f0'],
  ['High Tech Darkness', 'HighTechDarkness', '#00a6ff', '#4a4a4a'],
  ['One Dark', 'OneDark', '#98c379', '#5c6370'],
  ['TokyoNight', 'Tokyonight', '#7aa2f7', '#565f89'],
  ['Catppuccin Latte', 'CatppuccinLatte', '#8839ef', '#dce0e8'],
  ['Catppuccin Frappé', 'CatppuccinFrappe', '#ca9ee6', '#737994'],
  ['Catppuccin Macchiato', 'CatppuccinMacchiato', '#c6a0f6', '#6e738d'],
  ['Catppuccin Mocha', 'CatppuccinMocha', '#a66cf5', '#585b70'],
];
