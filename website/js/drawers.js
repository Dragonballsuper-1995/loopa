/**
 * Lumen OS 2 Inspired — Responsive Slab Navigation Manager
 * Handles view transitions between Discover, Movies, Series, Watchlist, and AI Radar
 * across the desktop Left Slab Rail and mobile Bottom Slab Capsule Dock.
 */

const SlabNavManager = {
    views: ['discover', 'movies', 'series', 'watchlist', 'ai'],
    activeView: 'discover',

    init() {
        this._bindNavButtons();
        this._bindAuthModal();
        this._bindAccountModal();

        // Connect user dropdown trigger to Account & Portability Modal
        const userTrigger = document.getElementById('userDropdownTrigger');
        if (userTrigger) {
            userTrigger.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                this.openAccountModal();
            });
        }

        const userMobile = document.getElementById('userDropdownTriggerMobile');
        if (userMobile) {
            userMobile.addEventListener('click', (e) => {
                e.preventDefault();
                e.stopPropagation();
                this.openAccountModal();
            });
        }
    },

    _bindNavButtons() {
        document.querySelectorAll('[data-nav]').forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.preventDefault();
                const view = btn.dataset.nav;
                if (view && typeof App !== 'undefined') {
                    App.navigateTo(view);
                }
            });
        });
    },

    _bindAccountModal() {
        const modal = document.getElementById('accountModal');
        const closeBtn = document.getElementById('btnAccountModalClose');
        if (closeBtn && modal) {
            closeBtn.addEventListener('click', () => this.closeAccountModal());
        }
        if (modal) {
            modal.addEventListener('click', (e) => {
                if (e.target === modal) this.closeAccountModal();
            });
        }
    },

    openAccountModal() {
        const modal = document.getElementById('accountModal');
        if (modal) {
            modal.classList.add('active');
            modal.classList.remove('opacity-0', 'pointer-events-none');
            if (typeof App !== 'undefined') {
                const isGuest = App.s.isGuest || !App.s.user || App.s.user.id === 'guest';
                const email = App.s.user?.email || 'guest@loopa';
                const handle = isGuest ? 'GUEST' : email.split('@')[0].toUpperCase();
                
                const handleEl = document.getElementById('accountModalHandle');
                if (handleEl) handleEl.textContent = handle;
                
                const emailEl = document.getElementById('dropdownEmail');
                if (emailEl) emailEl.textContent = isGuest ? 'Guest Mode (Local Storage)' : email;
                
                const badgeEl = document.getElementById('accountModalSyncBadge');
                if (badgeEl) {
                    badgeEl.textContent = isGuest ? 'Local Only' : 'Cloud Synced';
                    badgeEl.className = isGuest 
                        ? 'px-2.5 py-0.5 rounded-[10px] text-[10px] font-black uppercase bg-[#2C2C35] text-[#C9C5BC]'
                        : 'px-2.5 py-0.5 rounded-[10px] text-[10px] font-black uppercase bg-[#DFFF5E] text-[#141414]';
                }

                const signBtnText = document.getElementById('btnSignOutText');
                if (signBtnText) {
                    signBtnText.textContent = isGuest ? 'Sign In / Join' : 'Sign Out';
                }

                if (typeof App._updateSyncTime === 'function') App._updateSyncTime();
            }
        }
    },

    closeAccountModal() {
        const modal = document.getElementById('accountModal');
        if (modal) {
            modal.classList.remove('active');
            modal.classList.add('opacity-0', 'pointer-events-none');
        }
    },

    _bindAuthModal() {
        const modal = document.getElementById('authModal');
        const closeBtn = document.getElementById('btnAuthModalClose');
        if (closeBtn && modal) {
            closeBtn.addEventListener('click', () => this.closeAuthModal());
        }
        if (modal) {
            modal.addEventListener('click', (e) => {
                if (e.target === modal) this.closeAuthModal();
            });
        }
    },

    openAuthModal() {
        this.closeAccountModal();
        const modal = document.getElementById('authModal');
        if (modal) {
            modal.classList.add('active');
            modal.classList.remove('opacity-0', 'pointer-events-none');
            const emailInput = document.getElementById('authEmail');
            if (emailInput) emailInput.focus();
        }
    },

    closeAuthModal() {
        const modal = document.getElementById('authModal');
        if (modal) {
            modal.classList.remove('active');
            modal.classList.add('opacity-0', 'pointer-events-none');
        }
    },

    switchView(viewName) {
        if (!this.views.includes(viewName)) viewName = 'discover';
        this.activeView = viewName;

        // Dismiss modal and unlock scroll if user navigates while modal is open
        if (typeof App !== 'undefined' && typeof App.closeDrawer === 'function') {
            App.closeDrawer();
        } else {
            document.body.style.overflow = '';
            document.getElementById('detailModal')?.classList.remove('active');
        }

        // Update active class on all nav buttons (both desktop rail & mobile dock)
        document.querySelectorAll('[data-nav]').forEach(btn => {
            if (btn.dataset.nav === viewName) {
                btn.classList.add('active');
            } else {
                btn.classList.remove('active');
            }
        });

        // Toggle view containers
        this.views.forEach(v => {
            const el = document.getElementById(`view-${v}`);
            if (el) {
                if (v === viewName) {
                    el.classList.remove('hidden');
                    window.scrollTo({ top: 0, behavior: 'smooth' });
                } else {
                    el.classList.add('hidden');
                }
            }
        });

        // Ensure browse content wrapper is visible when search query is empty
        const searchInput = document.getElementById('searchInput');
        const searchContainer = document.getElementById('search-results-container');
        const browseContent = document.getElementById('radar-browse-content');
        if (!searchInput || searchInput.value.trim() === '') {
            if (searchContainer) searchContainer.classList.add('hidden');
            if (browseContent) browseContent.classList.remove('hidden');
        }
    }
};

window.SlabNavManager = SlabNavManager;

// Backward compatibility alias for any existing references
window.DrawersManager = {
    openDrawer(name) {
        if (name === 'watch') SlabNavManager.switchView('discover');
        else if (name === 'series') SlabNavManager.switchView('series');
        else if (name === 'discover') SlabNavManager.switchView('ai');
        else if (name === 'system') SlabNavManager.switchView('watchlist');
        else SlabNavManager.switchView('discover');
    },
    init() {
        SlabNavManager.init();
    }
};
