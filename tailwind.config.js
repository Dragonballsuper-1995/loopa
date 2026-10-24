/** @type {import('tailwindcss').Config} */
module.exports = {
    content: ["./website/**/*.{html,js}"],
    theme: {
        extend: {
            colors: {
                // Lumen OS 2 authentic "Slab" palette
                slabInk: '#141414',            // Solid dark ground & outlines
                slabPaper: '#F3F0E8',          // Warm light paper ground/slabs
                slabOrange: '#FF6A2B',        // High-voltage primary orange
                slabLime: '#DFFF5E',          // High-contrast electric lime
                slabLilac: '#C8B8FF',         // Soft geometric lilac
                slabSky: '#7FD4FF',           // Crisp geometric sky blue
                slabMutedInk: '#C9C5BC',      // Muted info text on ink
                
                // Compatibility aliases mapped to Slab system
                loopBase: '#141414',           // Ink background
                loopSurface: '#1F1F24',        // Secondary dark slab
                loopRaised: '#28282E',         // Raised ink tile
                loopAmber: '#FF6A2B',          // Orange primary accent
                loopAmberStrong: '#E05316',    
                loopAmberSubtle: '#331B10',    
                textPrimary: '#F3F0E8',        // Paper white high-contrast text
                textSecondary: '#C9C5BC',      // Refined muted text
                textMuted: '#8E8A82',          
                loopSuccess: '#DFFF5E',        // Slab Lime for success/watched
                loopError: '#FF4D4D',          // Error red
                accentCyan: '#7FD4FF',         // Slab Sky
                accentGold: '#FFD700',         
                accentPurple: '#C8B8FF',       // Slab Lilac
                loopBorderSubtle:  'rgba(255, 255, 255, 0.12)',
                loopBorderDefault: '#141414',  // Solid 2px ink border
                loopBorderStrong:  '#F3F0E8',  
            },
            fontFamily: {
                sans: ['"Bricolage Grotesque"', '"Plus Jakarta Sans"', 'sans-serif'],
                display: ['"Bricolage Grotesque"', 'sans-serif'],
            },
            borderRadius: {
                'sm': '8px',
                'md': '14px',
                'lg': '22px',                 // Signature Slab tile radius
                'xl': '30px',                 // Signature Slab drawer/modal radius
                '2xl': '36px',
            },
            boxShadow: {
                'none': 'none',
            }
        }
    }
};
