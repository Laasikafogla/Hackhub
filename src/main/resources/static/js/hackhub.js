/* ==========================================================================
   HackHub Core JavaScript
   Starfield, Mouse Glow, Sticky Nav, Toasts, Modals & Real-time Ajax
   ========================================================================== */

document.addEventListener('DOMContentLoaded', () => {
    const $ = (s, r = document) => r.querySelector(s);
    const $$ = (s, r = document) => [...r.querySelectorAll(s)];
    const rm = window.matchMedia && window.matchMedia('(prefers-reduced-motion:reduce)').matches;

    // 1. Toast Notification Helper
    window.toast = function(t, isError = false) {
        let container = $('.toast-container');
        if (!container) {
            container = document.createElement('div');
            container.className = 'toast-container';
            document.body.appendChild(container);
        }
        const toastEl = document.createElement('div');
        toastEl.className = 'toast';
        toastEl.style.borderColor = isError ? 'var(--state-danger)' : 'var(--acc1)';
        toastEl.innerHTML = isError ? '⚠️ ' + t : '✨ ' + t;
        container.appendChild(toastEl);
        setTimeout(() => toastEl.remove(), 3200);
    };

    window.showToast = window.toast;

    $$('[data-toast]').forEach(a => a.addEventListener('click', e => {
        e.preventDefault();
        window.toast(a.dataset.toast);
    }));

    // 2. Starfield Background Canvas
    const starCanvas = $('#stars');
    if (starCanvas) {
        const ctx = starCanvas.getContext('2d');
        let w, h, stars = [];

        function resizeStars() {
            w = starCanvas.width = window.innerWidth;
            h = starCanvas.height = window.innerHeight;
            stars = Array.from({ length: Math.min(140, Math.floor(w / 9)) }, () => ({
                x: Math.random() * w,
                y: Math.random() * h,
                r: Math.random() * 1.4 + 0.3,
                v: Math.random() * 0.15 + 0.03
            }));
        }

        function drawStars() {
            ctx.clearRect(0, 0, w, h);
            ctx.fillStyle = '#fff';
            stars.forEach(p => {
                ctx.globalAlpha = 0.4 + Math.random() * 0.18;
                ctx.beginPath();
                ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
                ctx.fill();
                if (!rm) {
                    p.y -= p.v;
                    if (p.y < 0) p.y = h;
                }
            });
            requestAnimationFrame(drawStars);
        }

        window.addEventListener('resize', resizeStars);
        resizeStars();
        drawStars();
    }

    // 3. Spotlight follows mouse & 3D Tilt Stage
    const spot = $('#spot');
    if (spot) {
        window.addEventListener('mousemove', e => {
            if (!rm) {
                spot.style.transform = `translate(${e.clientX * 0.06}px, ${e.clientY * 0.06}px)`;
            }
        });
    }

    const stage = $('#stage');
    const frame = $('#frame');
    if (stage && frame) {
        stage.addEventListener('mousemove', e => {
            if (!rm) {
                const r = stage.getBoundingClientRect();
                const x = (e.clientX - r.left) / r.width - 0.5;
                const y = (e.clientY - r.top) / r.height - 0.5;
                frame.style.transform = `perspective(1000px) rotateX(${18 - y * 12}deg) rotateY(${x * 12}deg) scale(0.95)`;
            }
        });
        stage.addEventListener('mouseleave', () => {
            frame.style.transform = 'perspective(1000px) rotateX(18deg) scale(0.95)';
        });
    }

    // 4. Header sticky on scroll & Mobile Hamburger Menu
    const header = $('header');
    const nav = $('#nav');
    const burger = $('#burger');
    if (burger && nav) {
        burger.onclick = () => {
            const open = nav.classList.toggle('open');
            burger.setAttribute('aria-expanded', open);
        };
        $$('#nav a').forEach(a => a.addEventListener('click', () => nav.classList.remove('open')));
    }

    window.addEventListener('scroll', () => {
        if (header) {
            header.classList.toggle('stuck', window.scrollY > 20);
        }
    }, { passive: true });

    // 5. Prevent double submit on forms
    $$('form').forEach(form => {
        form.addEventListener('submit', () => {
            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn && !submitBtn.disabled && form.checkValidity()) {
                submitBtn.disabled = true;
                submitBtn.innerHTML = '<span>Processing...</span>';
            }
        });
    });

    // 6. Tab Navigation
    const tabButtons = $$('.tab-btn');
    if (tabButtons.length > 0) {
        const urlParams = new URLSearchParams(window.location.search);
        const tabParam = urlParams.get('tab');
        if (tabParam) activateTab(tabParam);

        tabButtons.forEach(btn => {
            btn.addEventListener('click', () => {
                const targetTab = btn.getAttribute('data-tab');
                activateTab(targetTab);
                const newUrl = new URL(window.location);
                newUrl.searchParams.set('tab', targetTab);
                window.history.pushState({}, '', newUrl);
            });
        });
    }

    function activateTab(tabId) {
        const btn = $(`.tab-btn[data-tab="${tabId}"]`);
        const content = $(`#tab-${tabId}`);
        if (btn && content) {
            $$('.tab-btn').forEach(b => b.classList.remove('active'));
            $$('.tab-content').forEach(c => c.classList.remove('active'));
            btn.classList.add('active');
            content.classList.add('active');
            if (window.lucide) window.lucide.createIcons();
        }
    }

    // 7. Modals
    window.openModal = function(id) {
        const m = typeof id === 'string' ? $(id.startsWith('#') ? id : '#' + id) : id;
        if (m) m.classList.add('open');
    };

    window.closeModal = function(id) {
        const m = typeof id === 'string' ? $(id.startsWith('#') ? id : '#' + id) : id;
        if (m) m.classList.remove('open');
    };

    $$('.modal .x, .modal-backdrop .btn-secondary').forEach(b => {
        b.addEventListener('click', () => {
            const modal = b.closest('.modal, .modal-backdrop');
            if (modal) modal.classList.remove('open');
        });
    });

    $$('.modal, .modal-backdrop').forEach(m => {
        m.addEventListener('click', e => {
            if (e.target === m) m.classList.remove('open');
        });
    });

    window.addEventListener('keydown', e => {
        if (e.key === 'Escape') $$('.modal, .modal-backdrop').forEach(m => m.classList.remove('open'));
    });

    // 8. Judge Scoring Autosave & Live Calculation
    const scoreInputs = $$('.score-input');
    if (scoreInputs.length > 0) {
        const csrfToken = $('meta[name="_csrf"]')?.getAttribute('content');
        const csrfHeader = $('meta[name="_csrf_header"]')?.getAttribute('content');

        scoreInputs.forEach(input => {
            input.addEventListener('change', () => {
                const teamId = input.getAttribute('data-team-id');
                const criterionId = input.getAttribute('data-criterion-id');
                const eventId = input.getAttribute('data-event-id');
                const maxScore = parseFloat(input.getAttribute('data-max-score'));
                const val = parseFloat(input.value);

                const statusIndicator = $(`#status-${teamId}-${criterionId}`);
                const commentInput = $(`#comment-${teamId}-${criterionId}`);
                const commentVal = commentInput ? commentInput.value : '';

                if (isNaN(val) || val < 0 || val > maxScore) {
                    if (statusIndicator) {
                        statusIndicator.innerHTML = `<span style="color:var(--state-danger); font-size: 0.8rem;">Allowed: 0-${maxScore}</span>`;
                    }
                    return;
                }

                if (statusIndicator) {
                    statusIndicator.innerHTML = '<span style="color:var(--muted); font-size: 0.8rem;">Saving...</span>';
                }

                const headers = { 'Content-Type': 'application/json' };
                if (csrfToken && csrfHeader) {
                    headers[csrfHeader] = csrfToken;
                }

                fetch(`/api/events/${eventId}/scores`, {
                    method: 'POST',
                    headers: headers,
                    body: JSON.stringify({
                        teamId: teamId,
                        criterionId: criterionId,
                        value: val,
                        comment: commentVal
                    })
                })
                .then(res => res.json())
                .then(data => {
                    if (data.success) {
                        if (statusIndicator) {
                            statusIndicator.innerHTML = '<span style="color:var(--state-success); font-size: 0.8rem;">Saved ✓</span>';
                            setTimeout(() => { statusIndicator.innerHTML = ''; }, 2500);
                        }
                        const totalElem = $(`#total-${teamId}`);
                        if (totalElem && data.teamWeightedTotal !== undefined) {
                            totalElem.textContent = data.teamWeightedTotal.toFixed(2);
                        }
                    } else {
                        if (statusIndicator) {
                            statusIndicator.innerHTML = '<span style="color:var(--state-danger); font-size: 0.8rem;">Error!</span>';
                        }
                        window.toast(data.message || 'Failed to save score', true);
                    }
                })
                .catch(() => {
                    if (statusIndicator) {
                        statusIndicator.innerHTML = '<span style="color:var(--state-danger); font-size: 0.8rem;">Network error</span>';
                    }
                    window.toast('Network error saving score', true);
                });
            });
        });
    }

    // 9. Volunteer Check-In Toggle via Fetch API
    $$('.checkin-toggle-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            const eventId = btn.getAttribute('data-event-id');
            const teamId = btn.getAttribute('data-team-id');
            const csrfToken = $('meta[name="_csrf"]')?.getAttribute('content');
            const csrfHeader = $('meta[name="_csrf_header"]')?.getAttribute('content');

            const headers = { 'Content-Type': 'application/json' };
            if (csrfToken && csrfHeader) {
                headers[csrfHeader] = csrfToken;
            }

            fetch(`/api/events/${eventId}/teams/${teamId}/check-in`, {
                method: 'POST',
                headers: headers
            })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    const statusSpan = $(`#checkin-status-${teamId}`);
                    if (statusSpan) {
                        if (data.checkedIn) {
                            statusSpan.className = 'tag';
                            statusSpan.textContent = '✓ Checked-In';
                            btn.textContent = 'Check-Out';
                        } else {
                            statusSpan.className = 'tag p';
                            statusSpan.textContent = 'Pending';
                            btn.textContent = 'Check-In';
                        }
                    }
                    window.toast(data.checkedIn ? 'Team checked in' : 'Team checked out');
                } else {
                    window.toast(data.message || 'Error toggling check-in', true);
                }
            })
            .catch(() => {
                window.toast('Failed to toggle check-in', true);
            });
        });
    });

    // 10. Table Filter
    $$('[data-table-filter]').forEach(input => {
        const tableId = input.getAttribute('data-table-filter');
        const table = $(`#${tableId}`);
        if (table) {
            input.addEventListener('keyup', () => {
                const query = input.value.toLowerCase().trim();
                const rows = table.querySelectorAll('tbody tr');
                rows.forEach(row => {
                    row.style.display = row.textContent.toLowerCase().includes(query) ? '' : 'none';
                });
            });
        }
    });

    // 11. Live Leaderboard Polling
    const leaderboardContainer = $('#live-leaderboard-container');
    if (leaderboardContainer) {
        const eventId = leaderboardContainer.getAttribute('data-event-id');
        setInterval(() => {
            fetch(`/api/events/${eventId}/leaderboard`)
                .then(res => {
                    if (!res.ok) throw new Error('Polling failed');
                    return res.json();
                })
                .then(data => {
                    if (data && data.finalRankings) {
                        data.finalRankings.forEach(item => {
                            const scoreElem = $(`#rank-score-${item.teamId}`);
                            if (scoreElem && item.weightedAvg !== null) {
                                scoreElem.textContent = item.weightedAvg.toFixed(2);
                            }
                        });
                    }
                })
                .catch(() => {});
        }, 10000);
    }
});
