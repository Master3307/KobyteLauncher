// The basic colours have their names in text.ts, in this order. The launcher offers the same (gui/components/ColourButton.java).
export const basics = ['#e02b2b', '#f57900', '#f2b600', '#1f9d45', '#0fa796', '#1aa7ec', '#2563eb', '#7c3aed', '#e0389a', '#8b5a2b', '#f0f0f0', '#262626'];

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
