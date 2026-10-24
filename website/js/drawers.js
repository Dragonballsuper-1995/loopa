/**
 * Lumen OS 2 — Accordion Drawers Engine for Loopa
 * Manages the 4 physical stacked colored drawers (Watch, Series, Discover, System)
 * with spring physics and zero fake shadows/blur.
 */

const DrawersManager = {
    drawers: ['watch', 'series', 'discover', 'system'],
    activeDrawer: 'watch',
    isTransitioning: false,

    init() {
        this._bindDrawerTabs();
        this._updateDrawerHeights();
        window.addEventListener('resize', () => this._updateDrawerHeights());

        // Connect user dropdown trigger directly to the System drawer
        const userTrigger = document.getElementById('userDropdownTrigger');
        if (userTrigger) {
            userTrigger.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                this.openDrawer('system');
            });
        }
    },

    _bindDrawerTabs() {
        document.querySelectorAll('[data-drawer-trigger]').forEach(tab => {
            tab.addEventListener('click', (e) => {
                e.stopPropagation();
                const drawerName = tab.dataset.drawerTrigger;
                if (drawerName && drawerName !== this.activeDrawer) {
                    this.openDrawer(drawerName);
                }
            });
        });
    },

    openDrawer(name) {
        if (!this.drawers.includes(name) || this.activeDrawer === name) return;
        this.activeDrawer = name;
        this._updateDrawerHeights();

        // Update live expanded/collapsed classes
        document.querySelectorAll('.slab-drawer').forEach(el => {
            const dName = el.dataset.drawer;
            if (dName === name) {
                el.classList.add('is-expanded');
                el.classList.remove('is-collapsed');
                // Smooth scroll into visible range
                setTimeout(() => {
                    const top = el.getBoundingClientRect().top + window.pageYOffset - 80;
                    window.scrollTo({ top, behavior: 'smooth' });
                }, 100);
            } else {
                el.classList.remove('is-expanded');
                el.classList.add('is-collapsed');
            }
        });
    },

    _updateDrawerHeights() {
        const collapsedHeight = 64; // Tab height in px
        
        document.querySelectorAll('.slab-drawer').forEach(el => {
            const name = el.dataset.drawer;
            const content = el.querySelector('.drawer-content');
            if (name === this.activeDrawer) {
                el.style.maxHeight = '12000px';
                if (content) {
                    content.style.opacity = '1';
                    content.style.pointerEvents = 'auto';
                    content.style.display = 'block';
                }
            } else {
                el.style.maxHeight = `${collapsedHeight}px`;
                if (content) {
                    content.style.opacity = '0';
                    content.style.pointerEvents = 'none';
                    setTimeout(() => {
                        if (name !== this.activeDrawer) {
                            content.style.display = 'none';
                        }
                    }, 250);
                }
            }
        });
    }
};

window.DrawersManager = DrawersManager;
