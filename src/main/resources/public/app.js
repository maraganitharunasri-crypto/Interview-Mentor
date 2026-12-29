/* Interview Mentor - Technical Interview Preparation Trainer Frontend */
(() => {
    "use strict";

    const state = {
        user: null,
        token: localStorage.getItem("im_token") || "",
        dbMode: "local",
        dbDescription: "",
        categories: [],
        view: "dashboard",
        dashboard: null,
        questions: [],
        questionFilters: {
            category: "All",
            difficulty: "All",
            status: "All",
            search: ""
        },
        expandedQuestionId: null,
        mockSetup: {
            category: "All",
            difficulty: "Mixed",
            count: 5,
            timeLimitSec: 180
        },
        mockActive: null, // { session, questions, index, answersByQid, timerSec, timerHandle, startedAtMs, qStartedAtMs, showHint }
        mockReport: null, // { session, answers }
        progressData: null
    };

    const $ = (sel) => document.querySelector(sel);
    const $$ = (sel) => Array.from(document.querySelectorAll(sel));

    function esc(str) {
        if (str === null || str === undefined) return "";
        return String(str)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    function fmtDate(iso) {
        if (!iso) return "—";
        const d = new Date(iso);
        if (Number.isNaN(d.getTime())) return iso.slice(0, 10);
        return d.toLocaleDateString(undefined, { month: "short", day: "numeric", year: "numeric" });
    }

    function fmtDuration(sec) {
        const s = Math.max(0, Math.round(sec || 0));
        const m = Math.floor(s / 60);
        const r = s % 60;
        return m > 0 ? `${m}m ${String(r).padStart(2, "0")}s` : `${r}s`;
    }

    function fmtClock(sec) {
        const s = Math.max(0, Math.floor(sec));
        const m = Math.floor(s / 60);
        const r = s % 60;
        return `${String(m).padStart(2, "0")}:${String(r).padStart(2, "0")}`;
    }

    function scoreTone(score) {
        if (score >= 78) return "score-high";
        if (score >= 52) return "score-mid";
        return "score-low";
    }

    function diffBadgeClass(diff) {
        const d = (diff || "").toLowerCase();
        if (d === "easy") return "badge-easy";
        if (d === "hard") return "badge-hard";
        return "badge-medium";
    }

    function statusLabel(st) {
        if (st === "mastered") return "Mastered";
        if (st === "review") return "Needs Review";
        return "Unseen";
    }

    function toast(msg, type = "info") {
        const container = $("#toastContainer");
        const el = document.createElement("div");
        el.className = `toast ${type}`;
        el.textContent = msg;
        container.appendChild(el);
        setTimeout(() => {
            el.style.opacity = "0";
            el.style.transition = "opacity 0.2s";
            setTimeout(() => el.remove(), 220);
        }, 3000);
    }

    async function api(path, options = {}) {
        const headers = Object.assign({ "Content-Type": "application/json" }, options.headers || {});
        if (state.token) {
            headers["Authorization"] = `Bearer ${state.token}`;
        }
        const res = await fetch(path, {
            credentials: "same-origin",
            ...options,
            headers
        });
        let data = {};
        const ct = res.headers.get("Content-Type") || "";
        if (ct.includes("application/json")) {
            data = await res.json();
        }
        if (!res.ok) {
            const err = new Error(data.error || `Request failed (${res.status})`);
            err.status = res.status;
            throw err;
        }
        return data;
    }

    // ==================== THEME ====================
    function applyTheme(theme) {
        document.documentElement.setAttribute("data-theme", theme);
        localStorage.setItem("im_theme", theme);
        const dark = theme === "dark";
        $("#themeIconSun").classList.toggle("hidden", dark);
        $("#themeIconMoon").classList.toggle("hidden", !dark);
    }

    function toggleTheme() {
        const cur = document.documentElement.getAttribute("data-theme") || "light";
        applyTheme(cur === "dark" ? "light" : "dark");
    }

    // ==================== INIT & AUTH ====================
    async function init() {
        applyTheme(localStorage.getItem("im_theme") || "light");
        bindStaticEvents();
        await loadHealth();

        try {
            const me = await api("/api/auth/me");
            state.user = me.user;
            state.dbMode = me.databaseMode || state.dbMode;
            state.dbDescription = me.databaseDescription || state.dbDescription;
            enterApp();
        } catch {
            showAuthScreen();
        }
    }

    async function loadHealth() {
        try {
            const h = await api("/api/health");
            state.dbMode = h.databaseMode || "local";
            state.dbDescription = h.databaseDescription || "";
            state.categories = h.categories || [];
            $("#navQuestionCount").textContent = h.questionCount || 48;
            updateDbIndicators();
        } catch {
            $("#authDbStatus").textContent = "Backend unreachable — start Java server.";
        }
    }

    function updateDbIndicators() {
        const isMysql = state.dbMode === "mysql";
        const label = isMysql ? "MySQL Connected" : "Local Store (MySQL Offline)";
        const authDot = $("#authDbDot");
        authDot.className = `status-dot ${isMysql ? "mysql" : "local"}`;
        $("#authDbStatus").textContent = isMysql
            ? "Connected to MySQL Database"
            : "Ready (Persistent Local Store — MySQL optional)";

        const topBadge = $("#topbarDbBadge");
        topBadge.querySelector(".status-dot").className = `status-dot ${isMysql ? "mysql" : "local"}`;
        topBadge.title = state.dbDescription || label;
        $("#topbarDbText").textContent = label;
    }

    function showAuthScreen() {
        stopMockTimer();
        $("#appScreen").classList.add("hidden");
        $("#authScreen").classList.remove("hidden");
        updateDbIndicators();
    }

    async function enterApp() {
        $("#authScreen").classList.add("hidden");
        $("#appScreen").classList.remove("hidden");
        renderUserChrome();
        updateDbIndicators();
        await navigate(state.view || "dashboard");
    }

    function renderUserChrome() {
        if (!state.user) return;
        const name = state.user.fullName || "Student";
        $("#sidebarUserName").textContent = name;
        $("#sidebarUserRole").textContent = state.user.targetRole || "Software Engineer";
        $("#userAvatar").textContent = name.trim().charAt(0).toUpperCase() || "S";
    }

    function updateSidebarGoal(data) {
        if (!data) return;
        const done = data.todayCompleted || 0;
        const goal = data.dailyGoal || (state.user && state.user.dailyGoal) || 3;
        const pct = Math.min(100, Math.round((done / Math.max(1, goal)) * 100));
        $("#sidebarGoalText").textContent = `${done} / ${goal}`;
        $("#sidebarGoalFill").style.width = `${pct}%`;
        const streak = data.streakDays || 0;
        $("#sidebarStreakText").textContent = streak > 0
            ? `${streak}-day study streak active`
            : "Complete 1 item to start your streak";
    }

    function bindStaticEvents() {
        // Auth tabs
        $$("[data-auth-tab]").forEach((btn) => {
            btn.addEventListener("click", () => {
                const tab = btn.dataset.authTab;
                $$("[data-auth-tab]").forEach((b) => {
                    const active = b.dataset.authTab === tab;
                    b.classList.toggle("active", active);
                    b.setAttribute("aria-selected", active ? "true" : "false");
                });
                $("#loginForm").classList.toggle("hidden", tab !== "login");
                $("#registerForm").classList.toggle("hidden", tab !== "register");
                $("#authError").classList.add("hidden");
            });
        });

        $("#fillDemoBtn").addEventListener("click", () => {
            $("#loginEmail").value = "alex@interviewmentor.dev";
            $("#loginPassword").value = "Password123!";
            toast("Demo credentials filled. Click Sign In to explore!", "success");
        });

        $("#regPassword").addEventListener("input", (e) => {
            const val = e.target.value;
            let score = 0;
            if (val.length >= 8) score++;
            if (/[A-Z]/.test(val) && /[a-z]/.test(val)) score++;
            if (/\d/.test(val)) score++;
            if (/[^A-Za-z0-9]/.test(val)) score++;
            const widths = ["0%", "25%", "50%", "75%", "100%"];
            const colors = ["transparent", "#e11d48", "#d97706", "#0284c7", "#059669"];
            const labels = ["", "Weak", "Fair", "Good", "Strong"];
            $("#strengthFill").style.width = widths[score];
            $("#strengthFill").style.background = colors[score];
            $("#strengthLabel").textContent = val ? `Strength: ${labels[score]}` : "";
        });

        $("#loginForm").addEventListener("submit", async (e) => {
            e.preventDefault();
            await submitAuth("/api/auth/login", {
                email: $("#loginEmail").value.trim(),
                password: $("#loginPassword").value
            }, "#loginSubmit", "Signing in...");
        });

        $("#registerForm").addEventListener("submit", async (e) => {
            e.preventDefault();
            await submitAuth("/api/auth/register", {
                fullName: $("#regName").value.trim(),
                email: $("#regEmail").value.trim(),
                targetRole: $("#regRole").value.trim(),
                experienceLevel: $("#regLevel").value,
                password: $("#regPassword").value
            }, "#registerSubmit", "Creating account...");
        });

        $("#logoutBtn").addEventListener("click", async () => {
            try { await api("/api/auth/logout", { method: "POST" }); } catch {}
            state.user = null;
            state.token = "";
            state.mockActive = null;
            state.mockReport = null;
            localStorage.removeItem("im_token");
            showAuthScreen();
            toast("Signed out cleanly.");
        });

        // Navigation
        $$(".nav-item").forEach((btn) => {
            btn.addEventListener("click", () => {
                closeMobileSidebar();
                navigate(btn.dataset.view);
            });
        });

        $("#quickMockBtn").addEventListener("click", () => navigate("mock"));
        $("#themeToggleBtn").addEventListener("click", toggleTheme);

        // Mobile sidebar
        $("#openSidebarBtn").addEventListener("click", () => {
            $("#sidebar").classList.add("open");
            $("#sidebarBackdrop").classList.remove("hidden");
        });
        $("#closeSidebarBtn").addEventListener("click", closeMobileSidebar);
        $("#sidebarBackdrop").addEventListener("click", closeMobileSidebar);

        // Profile modal
        $("#openProfileBtn").addEventListener("click", openProfileModal);
        $("#openProfileFromSidebar").addEventListener("click", openProfileModal);
        $("#closeProfileModal").addEventListener("click", () => $("#profileModal").classList.add("hidden"));
        $("#cancelProfileModal").addEventListener("click", () => $("#profileModal").classList.add("hidden"));
        $("#profileModal").addEventListener("click", (e) => {
            if (e.target.id === "profileModal") $("#profileModal").classList.add("hidden");
        });

        $("#profileForm").addEventListener("submit", async (e) => {
            e.preventDefault();
            try {
                const res = await api("/api/auth/profile", {
                    method: "PUT",
                    body: JSON.stringify({
                        fullName: $("#profName").value.trim(),
                        targetRole: $("#profRole").value.trim(),
                        experienceLevel: $("#profLevel").value,
                        dailyGoal: Number($("#profGoal").value) || 3
                    })
                });
                state.user = res.user;
                renderUserChrome();
                $("#profileModal").classList.add("hidden");
                toast("Profile settings updated.", "success");
                if (state.view === "dashboard") await loadDashboard();
            } catch (err) {
                toast(err.message, "error");
            }
        });

        // Report modal
        $("#closeReportModal").addEventListener("click", () => $("#reportModal").classList.add("hidden"));
        $("#reportModal").addEventListener("click", (e) => {
            if (e.target.id === "reportModal") $("#reportModal").classList.add("hidden");
        });
    }

    function closeMobileSidebar() {
        $("#sidebar").classList.remove("open");
        $("#sidebarBackdrop").classList.add("hidden");
    }

    async function submitAuth(url, payload, btnSel, loadingText) {
        const errBox = $("#authError");
        errBox.classList.add("hidden");
        const btn = $(btnSel);
        const orig = btn.textContent;
        btn.disabled = true;
        btn.textContent = loadingText;
        try {
            const res = await api(url, { method: "POST", body: JSON.stringify(payload) });
            state.user = res.user;
            state.token = res.token || "";
            if (state.token) localStorage.setItem("im_token", state.token);
            state.dbMode = res.databaseMode || state.dbMode;
            state.view = "dashboard";
            toast(`Welcome, ${state.user.fullName}!`, "success");
            await enterApp();
        } catch (err) {
            errBox.textContent = err.message;
            errBox.classList.remove("hidden");
        } finally {
            btn.disabled = false;
            btn.textContent = orig;
        }
    }

    function openProfileModal() {
        if (!state.user) return;
        $("#profName").value = state.user.fullName || "";
        $("#profRole").value = state.user.targetRole || "Software Engineer";
        $("#profLevel").value = state.user.experienceLevel || "Junior";
        $("#profGoal").value = state.user.dailyGoal || 3;
        $("#profileDbInfo").innerHTML = `<strong>Database Backend:</strong> ${esc(state.dbDescription || state.dbMode)}<br><small>Configure MySQL credentials in <code>config/db.properties</code> and add <code>mysql-connector-j</code> to <code>lib/</code> to switch directly to live MySQL 8+.</small>`;
        $("#profileModal").classList.remove("hidden");
    }

    // ==================== ROUTER ====================
    async function navigate(view) {
        state.view = view;
        $$(".nav-item").forEach((b) => b.classList.toggle("active", b.dataset.view === view));
        $$(".view").forEach((v) => v.classList.toggle("active", v.id === `view-${view}`));

        const titles = {
            dashboard: ["Dashboard", "Your personalized preparation snapshot and daily goals."],
            questions: ["Technical Question Bank", "Study curated answers, code snippets, follow-ups, and personal notes."],
            mock: ["Mock Interview Practice", "Simulate timed technical interviews with instant Java rubric feedback."],
            progress: ["Progress & Analytics", "Measure readiness, category mastery, mock score trends, and export reports."]
        };
        const [title, sub] = titles[view] || titles.dashboard;
        $("#pageTitle").textContent = title;
        $("#pageSubtitle").textContent = sub;

        if (view === "dashboard") await loadDashboard();
        else if (view === "questions") await loadQuestions();
        else if (view === "mock") renderMockView();
        else if (view === "progress") await loadProgress();
    }

    // ==================== VIEW 1: DASHBOARD ====================
    async function loadDashboard() {
        const el = $("#view-dashboard");
        try {
            const d = await api("/api/dashboard");
            state.dashboard = d;
            updateSidebarGoal(d);
            renderDashboard(d);
        } catch (err) {
            el.innerHTML = `<div class="card empty-state"><strong>Could not load dashboard</strong><span>${esc(err.message)}</span></div>`;
        }
    }

    function renderDashboard(d) {
        const firstName = (state.user?.fullName || "Student").split(" ")[0];
        const masteredPct = d.totalQuestions ? Math.round((d.masteredCount / d.totalQuestions) * 100) : 0;

        $("#view-dashboard").innerHTML = `
            <div class="welcome-banner">
                <div>
                    <h2>Ready to level up, ${esc(firstName)}?</h2>
                    <p>You've mastered <strong>${d.masteredCount} of ${d.totalQuestions}</strong> technical questions (${masteredPct}%) targeting <strong>${esc(state.user?.targetRole || "Software Engineer")}</strong>. Suggested focus today: <strong>${esc(d.weakestCategory)}</strong>.</p>
                </div>
                <div class="banner-actions">
                    <button class="btn btn-white" id="dashStartMockBtn">Start Mock Interview</button>
                    <button class="btn btn-outline-white" id="dashBrowseQBtn">Browse Q&amp;A Bank</button>
                </div>
            </div>

            <div class="grid-4">
                <div class="kpi-card">
                    <span class="kpi-label">Readiness Score</span>
                    <span class="kpi-value kpi-accent">${d.readinessScore}<small style="font-size:1rem;font-weight:600">/100</small></span>
                    <span class="kpi-sub">Blends mastery, mock scores &amp; streak</span>
                </div>
                <div class="kpi-card">
                    <span class="kpi-label">Questions Mastered</span>
                    <span class="kpi-value kpi-emerald">${d.masteredCount} <small style="font-size:0.95rem;color:var(--text-muted);font-weight:600">/ ${d.totalQuestions}</small></span>
                    <span class="kpi-sub">${d.reviewCount} flagged for review &bull; ${d.bookmarkedCount} saved</span>
                </div>
                <div class="kpi-card">
                    <span class="kpi-label">Average Mock Score</span>
                    <span class="kpi-value">${d.completedMocks ? `${d.avgMockScore}%` : "—"}</span>
                    <span class="kpi-sub">${d.completedMocks} completed &bull; Best: ${d.completedMocks ? `${d.bestMockScore}%` : "—"}</span>
                </div>
                <div class="kpi-card">
                    <span class="kpi-label">Current Streak</span>
                    <span class="kpi-value kpi-amber">${d.streakDays} ${d.streakDays === 1 ? "day" : "days"}</span>
                    <span class="kpi-sub">Today: ${d.todayCompleted}/${d.dailyGoal} goal &bull; ~${d.totalStudyMinutes} min</span>
                </div>
            </div>

            <div class="grid-dash-main">
                <div class="card">
                    <div class="card-header">
                        <div>
                            <h3>Topic Mastery Breakdown</h3>
                            <p>Combined mastered and review progress across all 6 tracks</p>
                        </div>
                        <button class="btn btn-soft btn-xs" id="dashOpenProgressBtn">Full Analytics</button>
                    </div>
                    <div class="mastery-list">
                        ${(d.categoryMastery || []).map((c) => `
                            <div class="mastery-item">
                                <div class="mastery-row">
                                    <strong>${esc(c.category)}</strong>
                                    <span>${c.mastered}/${c.total} mastered &bull; ${c.masteryPercent}%${c.avgScore ? ` &bull; Avg mock ${c.avgScore}%` : ""}</span>
                                </div>
                                <div class="progress-track">
                                    <div class="progress-fill ${c.masteryPercent >= 70 ? "emerald" : c.masteryPercent >= 40 ? "" : "amber"}" style="width:${c.masteryPercent}%"></div>
                                </div>
                            </div>
                        `).join("")}
                    </div>
                </div>

                <div class="card">
                    <div class="card-header">
                        <div>
                            <h3>Readiness &amp; Weekly Activity</h3>
                            <p>Activities logged over the last 7 days</p>
                        </div>
                    </div>
                    <div class="ring-wrap" style="margin-bottom:18px;">
                        ${buildReadinessRingSvg(d.readinessScore)}
                        <div class="ring-details">
                            <div class="ring-stat"><span class="dot" style="background:var(--emerald)"></span><span><strong>${d.masteredCount}</strong> Mastered</span></div>
                            <div class="ring-stat"><span class="dot" style="background:var(--amber)"></span><span><strong>${d.reviewCount}</strong> Needs Review</span></div>
                            <div class="ring-stat"><span class="dot" style="background:var(--border-strong)"></span><span><strong>${Math.max(0, d.totalQuestions - d.masteredCount - d.reviewCount)}</strong> Unseen</span></div>
                        </div>
                    </div>
                    <div class="chart-box">${buildWeeklyBarChartSvg(d.weeklyActivity || [])}</div>
                </div>
            </div>

            <div class="grid-2">
                <div class="card">
                    <div class="card-header">
                        <div>
                            <h3>Recommended Next Questions</h3>
                            <p>Prioritizes flagged review items &amp; weakest topic</p>
                        </div>
                        <button class="btn btn-secondary btn-xs" id="dashAllQBtn">View All</button>
                    </div>
                    <div class="list-stack">
                        ${(d.recommendedQuestions || []).length ? d.recommendedQuestions.map((q) => `
                            <div class="mini-row">
                                <div class="mini-row-main">
                                    <strong>${esc(q.title)}</strong>
                                    <span>${esc(q.category)} &bull; ${esc(q.difficulty)} &bull; ${statusLabel(q.status)}</span>
                                </div>
                                <button class="btn btn-soft btn-xs" data-open-question="${q.id}">Study</button>
                            </div>
                        `).join("") : `<div class="empty-state"><strong>You've mastered every question!</strong><span>Launch a hard mock interview to keep sharp.</span></div>`}
                    </div>
                </div>

                <div class="card">
                    <div class="card-header">
                        <div>
                            <h3>Recent Mock Interviews</h3>
                            <p>Open any scorecard to review model answers</p>
                        </div>
                        <button class="btn btn-secondary btn-xs" id="dashNewMockBtn">New Mock</button>
                    </div>
                    <div class="list-stack">
                        ${(d.recentMocks || []).length ? d.recentMocks.map((m) => `
                            <div class="mini-row">
                                <div class="mini-row-main">
                                    <strong>${esc(m.category)} &mdash; ${m.questionCount} questions</strong>
                                    <span>${fmtDate(m.completedAt || m.startedAt)} &bull; ${esc(m.grade)} &bull; ${fmtDuration(m.totalDurationSec)}</span>
                                </div>
                                <div style="display:flex;align-items:center;gap:8px;">
                                    <span class="badge ${m.overallScore >= 75 ? "badge-mastered" : m.overallScore >= 50 ? "badge-medium" : "badge-hard"}">${m.overallScore}%</span>
                                    <button class="btn btn-secondary btn-xs" data-view-report="${m.id}">Report</button>
                                </div>
                            </div>
                        `).join("") : `<div class="empty-state"><strong>No mock interviews yet</strong><span>Take your first timed mock to benchmark your readiness.</span><button class="btn btn-primary btn-sm" id="dashFirstMockBtn">Start First Mock</button></div>`}
                    </div>
                </div>
            </div>
        `;

        $("#dashStartMockBtn").addEventListener("click", () => navigate("mock"));
        $("#dashNewMockBtn").addEventListener("click", () => navigate("mock"));
        $("#dashFirstMockBtn")?.addEventListener("click", () => navigate("mock"));
        $("#dashBrowseQBtn").addEventListener("click", () => navigate("questions"));
        $("#dashAllQBtn").addEventListener("click", () => navigate("questions"));
        $("#dashOpenProgressBtn").addEventListener("click", () => navigate("progress"));

        $$("[data-open-question]").forEach((btn) => {
            btn.addEventListener("click", () => {
                state.questionFilters = { category: "All", difficulty: "All", status: "All", search: "" };
                state.expandedQuestionId = Number(btn.dataset.openQuestion);
                navigate("questions");
            });
        });
        $$("[data-view-report]").forEach((btn) => {
            btn.addEventListener("click", () => openReportModal(Number(btn.dataset.viewReport)));
        });
    }

    function buildReadinessRingSvg(score) {
        const clamped = Math.max(0, Math.min(100, score || 0));
        const r = 52;
        const c = 2 * Math.PI * r;
        const dashOffset = c - (clamped / 100) * c;
        const stroke = clamped >= 75 ? "#059669" : clamped >= 45 ? "#4f46e5" : "#d97706";
        return `
            <svg class="ring-svg" viewBox="0 0 132 132" role="img" aria-label="Readiness score ${clamped} out of 100">
                <circle cx="66" cy="66" r="${r}" fill="none" stroke="var(--bg)" stroke-width="12"/>
                <circle cx="66" cy="66" r="${r}" fill="none" stroke="${stroke}" stroke-width="12"
                        stroke-linecap="round" stroke-dasharray="${c.toFixed(1)}" stroke-dashoffset="${dashOffset.toFixed(1)}"
                        transform="rotate(-90 66 66)"/>
                <text x="66" y="64" text-anchor="middle" font-size="28" font-weight="800" fill="var(--text)">${clamped}</text>
                <text x="66" y="83" text-anchor="middle" font-size="11" font-weight="600" fill="var(--text-muted)">READY</text>
            </svg>
        `;
    }

    function buildWeeklyBarChartSvg(days) {
        const maxVal = Math.max(3, ...days.map((d) => d.count));
        const w = 360, h = 132, padB = 26, padT = 18;
        const plotH = h - padB - padT;
        const slot = w / Math.max(1, days.length);
        const barW = 28;
        const bars = days.map((d, i) => {
            const bh = Math.max(4, (d.count / maxVal) * plotH);
            const x = i * slot + (slot - barW) / 2;
            const y = padT + (plotH - bh);
            const fill = d.count > 0 ? "#4f46e5" : "var(--border)";
            return `
                <g>
                    <rect x="${x.toFixed(1)}" y="${y.toFixed(1)}" width="${barW}" height="${bh.toFixed(1)}" rx="6" fill="${fill}">
                        <title>${esc(d.date)}: ${d.count} activities</title>
                    </rect>
                    <text x="${(x + barW / 2).toFixed(1)}" y="${(y - 5).toFixed(1)}" text-anchor="middle" font-size="10" font-weight="700" fill="var(--text-muted)">${d.count > 0 ? d.count : ""}</text>
                    <text x="${(x + barW / 2).toFixed(1)}" y="${h - 8}" text-anchor="middle" font-size="10" font-weight="600" fill="var(--text-soft)">${esc(d.label)}</text>
                </g>
            `;
        }).join("");
        return `<svg class="svg-chart" viewBox="0 0 ${w} ${h}" role="img" aria-label="Weekly practice activity">${bars}</svg>`;
    }

    // ==================== VIEW 2: QUESTION BANK ====================
    let searchDebounce = null;

    async function loadQuestions() {
        const f = state.questionFilters;
        const params = new URLSearchParams();
        if (f.category !== "All") params.set("category", f.category);
        if (f.difficulty !== "All") params.set("difficulty", f.difficulty);
        if (f.status !== "All") params.set("status", f.status);
        if (f.search.trim()) params.set("search", f.search.trim());

        try {
            const res = await api(`/api/questions?${params.toString()}`);
            state.questions = res.questions || [];
            if (res.categories && res.categories.length) state.categories = res.categories;
            renderQuestionsShell(res.categoryCounts || {});
            renderQuestionCards();
        } catch (err) {
            $("#view-questions").innerHTML = `<div class="card empty-state"><strong>Failed loading questions</strong><span>${esc(err.message)}</span></div>`;
        }
    }

    function renderQuestionsShell(counts) {
        const f = state.questionFilters;
        const allCats = ["All", ...state.categories];

        $("#view-questions").innerHTML = `
            <div class="card filter-bar">
                <div class="filter-row">
                    <input type="search" id="qSearchInput" class="search-input" placeholder="Search titles, prompts, or tags (e.g., HashMap, B+ tree, JWT)..." value="${esc(f.search)}">
                    <select id="qDiffSelect" class="filter-select" aria-label="Difficulty filter">
                        ${["All", "Easy", "Medium", "Hard"].map((d) => `<option value="${d}" ${f.difficulty === d ? "selected" : ""}>${d === "All" ? "All Difficulties" : d}</option>`).join("")}
                    </select>
                    <select id="qStatusSelect" class="filter-select" aria-label="Status filter">
                        <option value="All" ${f.status === "All" ? "selected" : ""}>All Status</option>
                        <option value="unseen" ${f.status === "unseen" ? "selected" : ""}>Unseen</option>
                        <option value="review" ${f.status === "review" ? "selected" : ""}>Needs Review</option>
                        <option value="mastered" ${f.status === "mastered" ? "selected" : ""}>Mastered</option>
                        <option value="bookmarked" ${f.status === "bookmarked" ? "selected" : ""}>Bookmarked</option>
                    </select>
                </div>
                <div class="pill-row">
                    ${allCats.map((cat) => `
                        <button class="pill-btn ${f.category === cat ? "active" : ""}" data-cat-pill="${esc(cat)}">
                            ${esc(cat)}${cat !== "All" && counts[cat] ? ` (${counts[cat]})` : ""}
                        </button>
                    `).join("")}
                </div>
            </div>
            <div id="qResultsMeta" class="muted" style="font-size:0.84rem;"></div>
            <div id="qCardsList" class="q-list"></div>
        `;

        $("#qSearchInput").addEventListener("input", (e) => {
            state.questionFilters.search = e.target.value;
            clearTimeout(searchDebounce);
            searchDebounce = setTimeout(loadQuestionsFilteredOnly, 200);
        });
        $("#qDiffSelect").addEventListener("change", (e) => {
            state.questionFilters.difficulty = e.target.value;
            loadQuestionsFilteredOnly();
        });
        $("#qStatusSelect").addEventListener("change", (e) => {
            state.questionFilters.status = e.target.value;
            loadQuestionsFilteredOnly();
        });
        $$("[data-cat-pill]").forEach((btn) => {
            btn.addEventListener("click", () => {
                state.questionFilters.category = btn.dataset.catPill;
                $$("[data-cat-pill]").forEach((b) => b.classList.toggle("active", b === btn));
                loadQuestionsFilteredOnly();
            });
        });
    }

    async function loadQuestionsFilteredOnly() {
        const f = state.questionFilters;
        const params = new URLSearchParams();
        if (f.category !== "All") params.set("category", f.category);
        if (f.difficulty !== "All") params.set("difficulty", f.difficulty);
        if (f.status !== "All") params.set("status", f.status);
        if (f.search.trim()) params.set("search", f.search.trim());
        try {
            const res = await api(`/api/questions?${params.toString()}`);
            state.questions = res.questions || [];
            renderQuestionCards();
        } catch (err) {
            toast(err.message, "error");
        }
    }

    function renderQuestionCards() {
        const meta = $("#qResultsMeta");
        const container = $("#qCardsList");
        if (!container) return;

        meta.textContent = `Showing ${state.questions.length} ${state.questions.length === 1 ? "question" : "questions"}`;

        if (!state.questions.length) {
            container.innerHTML = `<div class="card empty-state"><strong>No matching questions</strong><span>Try clearing your search or switching category/difficulty filters.</span></div>`;
            return;
        }

        container.innerHTML = state.questions.map((q) => {
            const exp = state.expandedQuestionId === q.id;
            const stClass = q.status === "mastered" ? "badge-mastered" : q.status === "review" ? "badge-review" : "badge-unseen";
            return `
                <article class="q-card ${exp ? "expanded" : ""}" data-qcard="${q.id}">
                    <div class="q-head" data-toggle-q="${q.id}">
                        <div class="q-head-main">
                            <div class="q-badges">
                                <span class="badge badge-cat">${esc(q.category)}</span>
                                <span class="badge ${diffBadgeClass(q.difficulty)}">${esc(q.difficulty)}</span>
                                <span class="badge ${stClass}">${statusLabel(q.status)}</span>
                                ${q.lastScore !== null && q.lastScore !== undefined ? `<span class="badge badge-sky">Last Mock: ${q.lastScore}%</span>` : ""}
                            </div>
                            <h3 class="q-title">${esc(q.title)}</h3>
                            <p class="q-prompt-preview">${esc(q.prompt)}</p>
                        </div>
                        <div class="q-head-actions">
                            <button type="button" class="bookmark-btn ${q.bookmarked ? "active" : ""}" data-bm-q="${q.id}" title="${q.bookmarked ? "Remove bookmark" : "Bookmark question"}" aria-label="Bookmark">
                                ${q.bookmarked ? "&#9733;" : "&#9734;"}
                            </button>
                            <button type="button" class="btn btn-secondary btn-xs" data-toggle-q="${q.id}">${exp ? "Hide" : "Reveal"}</button>
                        </div>
                    </div>
                    ${exp ? renderQuestionExpandedBody(q) : ""}
                </article>
            `;
        }).join("");

        $$("[data-toggle-q]").forEach((el) => {
            el.addEventListener("click", (e) => {
                if (e.target.closest("[data-bm-q]")) return;
                const qid = Number(el.dataset.toggleQ);
                state.expandedQuestionId = state.expandedQuestionId === qid ? null : qid;
                renderQuestionCards();
            });
        });

        $$("[data-bm-q]").forEach((btn) => {
            btn.addEventListener("click", async (e) => {
                e.stopPropagation();
                const qid = Number(btn.dataset.bmQ);
                const q = state.questions.find((x) => x.id === qid);
                if (!q) return;
                await updateQuestionProgress(qid, { bookmarked: !q.bookmarked },
                    !q.bookmarked ? "Bookmarked question." : "Removed bookmark.");
            });
        });

        $$("[data-set-status]").forEach((btn) => {
            btn.addEventListener("click", async () => {
                const qid = Number(btn.dataset.qid);
                const st = btn.dataset.setStatus;
                await updateQuestionProgress(qid, { status: st },
                    st === "mastered" ? "Marked as Mastered!" : st === "review" ? "Added to Review list." : "Reset to Unseen.");
            });
        });

        $$("[data-save-note]").forEach((btn) => {
            btn.addEventListener("click", async () => {
                const qid = Number(btn.dataset.saveNote);
                const ta = $(`#note-${qid}`);
                await updateQuestionProgress(qid, { personalNote: ta.value }, "Personal note saved.");
            });
        });

        $$("[data-copy-code]").forEach((btn) => {
            btn.addEventListener("click", async () => {
                const qid = Number(btn.dataset.copyCode);
                const q = state.questions.find((x) => x.id === qid);
                if (!q || !q.codeSnippet) return;
                try {
                    await navigator.clipboard.writeText(q.codeSnippet);
                    toast("Code snippet copied!", "success");
                } catch {
                    toast("Copy failed — select text manually.", "error");
                }
            });
        });

        $$("[data-mock-cat]").forEach((btn) => {
            btn.addEventListener("click", () => {
                state.mockSetup.category = btn.dataset.mockCat;
                state.mockActive = null;
                state.mockReport = null;
                navigate("mock");
            });
        });
    }

    function renderQuestionExpandedBody(q) {
        return `
            <div class="q-body">
                <div class="q-section">
                    <h4>Model Answer</h4>
                    <p class="q-answer-text">${esc(q.idealAnswer)}</p>
                </div>
                ${q.codeSnippet ? `
                    <div class="code-block-wrap">
                        <div class="code-bar">
                            <span>${esc(q.codeLanguage || "code")}</span>
                            <button type="button" data-copy-code="${q.id}">Copy</button>
                        </div>
                        <pre class="code-block"><code>${esc(q.codeSnippet)}</code></pre>
                    </div>
                ` : ""}
                <div class="q-section">
                    <h4>Key Talking Points (Rubric Checklist)</h4>
                    <div class="kp-grid">
                        ${(q.keyPoints || []).map((kp) => `<span class="kp-chip">&#10003; ${esc(kp)}</span>`).join("")}
                    </div>
                </div>
                ${q.followUp ? `
                    <div class="followup-box">
                        <strong>Likely Interviewer Follow-Up:</strong> ${esc(q.followUp)}
                    </div>
                ` : ""}
                <div class="q-section note-box">
                    <h4>Personal Study Notes</h4>
                    <textarea id="note-${q.id}" placeholder="Jot down your own explanation, mnemonic, or edge cases to remember...">${esc(q.personalNote || "")}</textarea>
                    <div>
                        <button type="button" class="btn btn-secondary btn-xs" data-save-note="${q.id}">Save Note</button>
                    </div>
                </div>
                <div class="q-footer-bar">
                    <div style="display:flex;gap:8px;flex-wrap:wrap;">
                        <button type="button" class="btn btn-success btn-sm ${q.status === "mastered" ? "active" : ""}" data-qid="${q.id}" data-set-status="mastered">&#10003; Mastered</button>
                        <button type="button" class="btn btn-warning btn-sm ${q.status === "review" ? "active" : ""}" data-qid="${q.id}" data-set-status="review">&#9873; Needs Review</button>
                        ${q.status !== "unseen" ? `<button type="button" class="btn btn-secondary btn-sm" data-qid="${q.id}" data-set-status="unseen">Reset</button>` : ""}
                    </div>
                    <button type="button" class="btn btn-soft btn-sm" data-mock-cat="${esc(q.category)}">Practice ${esc(q.category)} Mock &rarr;</button>
                </div>
            </div>
        `;
    }

    async function updateQuestionProgress(questionId, body, successMsg) {
        try {
            const res = await api(`/api/questions/${questionId}/progress`, {
                method: "PUT",
                body: JSON.stringify(body)
            });
            const updated = res.question;
            const idx = state.questions.findIndex((q) => q.id === questionId);
            if (idx >= 0) state.questions[idx] = updated;
            renderQuestionCards();
            toast(successMsg, "success");
            // Keep sidebar goal live quietly
            api("/api/dashboard").then((d) => { state.dashboard = d; updateSidebarGoal(d); }).catch(() => {});
        } catch (err) {
            toast(err.message, "error");
        }
    }

    // ==================== VIEW 3: MOCK INTERVIEW ====================
    function renderMockView() {
        if (state.mockReport) {
            renderMockReportView();
        } else if (state.mockActive) {
            renderMockActiveStage();
        } else {
            renderMockSetupScreen();
        }
    }

    function renderMockSetupScreen() {
        const s = state.mockSetup;
        const cats = ["All", ...state.categories];

        $("#view-mock").innerHTML = `
            <div class="mock-setup-grid">
                <div class="card" style="display:flex;flex-direction:column;gap:20px;">
                    <div>
                        <h3 style="font-size:1.15rem;margin-bottom:4px;">Configure Your Mock Interview</h3>
                        <p class="muted" style="font-size:0.86rem;">Answers are evaluated instantly by the Java rubric engine for technical concept coverage, depth, and reasoning structure.</p>
                    </div>

                    <div class="field">
                        <span>Interview Track</span>
                        <select id="mockCatSelect">
                            ${cats.map((c) => `<option value="${esc(c)}" ${s.category === c ? "selected" : ""}>${c === "All" ? "All Tracks (Mixed Technical)" : esc(c)}</option>`).join("")}
                        </select>
                    </div>

                    <div class="field">
                        <span>Difficulty Level</span>
                        <div class="option-chips">
                            ${["Mixed", "Easy", "Medium", "Hard"].map((d) => `
                                <button type="button" class="option-chip ${s.difficulty === d ? "active" : ""}" data-mock-diff="${d}">${d}</button>
                            `).join("")}
                        </div>
                    </div>

                    <div class="field">
                        <span>Number of Questions</span>
                        <div class="option-chips">
                            ${[3, 5, 8].map((n) => `
                                <button type="button" class="option-chip ${s.count === n ? "active" : ""}" data-mock-count="${n}">${n} Questions</button>
                            `).join("")}
                        </div>
                    </div>

                    <div class="field">
                        <span>Timer Per Question</span>
                        <div class="option-chips">
                            ${[
                                [0, "Untimed"],
                                [120, "2 min"],
                                [180, "3 min"],
                                [300, "5 min"]
                            ].map(([sec, lbl]) => `
                                <button type="button" class="option-chip ${s.timeLimitSec === sec ? "active" : ""}" data-mock-time="${sec}">${lbl}</button>
                            `).join("")}
                        </div>
                    </div>

                    <div>
                        <button class="btn btn-primary btn-block" id="launchMockBtn">Launch Live Mock Interview &rarr;</button>
                    </div>
                </div>

                <div class="card" style="display:flex;flex-direction:column;gap:14px;">
                    <h3>How Scoring Works</h3>
                    <div class="mini-row">
                        <div class="mini-row-main">
                            <strong>Concept Coverage (70 pts)</strong>
                            <span>Checks how many core technical talking points &amp; trade-offs you explain.</span>
                        </div>
                    </div>
                    <div class="mini-row">
                        <div class="mini-row-main">
                            <strong>Structure &amp; Depth (30 pts)</strong>
                            <span>Rewards clear reasoning, Big-O/complexity mentions, examples, and concise structure.</span>
                        </div>
                    </div>
                    <div class="info-box">
                        <strong>Interview Tip:</strong> Aim for <strong>45–120 words</strong> per response. Lead with the core mechanism, add time/space complexity or trade-offs, and finish with a real-world example or edge case.
                    </div>
                    <div style="margin-top:auto;">
                        <h4 style="font-size:0.8rem;text-transform:uppercase;color:var(--text-muted);letter-spacing:0.04em;margin-bottom:8px;">Past Sessions</h4>
                        <div id="mockSetupHistory" class="list-stack"><span class="muted" style="font-size:0.84rem;">Loading history...</span></div>
                    </div>
                </div>
            </div>
        `;

        $("#mockCatSelect").addEventListener("change", (e) => { state.mockSetup.category = e.target.value; });
        $$("[data-mock-diff]").forEach((b) => b.addEventListener("click", () => {
            state.mockSetup.difficulty = b.dataset.mockDiff;
            $$("[data-mock-diff]").forEach((x) => x.classList.toggle("active", x === b));
        }));
        $$("[data-mock-count]").forEach((b) => b.addEventListener("click", () => {
            state.mockSetup.count = Number(b.dataset.mockCount);
            $$("[data-mock-count]").forEach((x) => x.classList.toggle("active", x === b));
        }));
        $$("[data-mock-time]").forEach((b) => b.addEventListener("click", () => {
            state.mockSetup.timeLimitSec = Number(b.dataset.mockTime);
            $$("[data-mock-time]").forEach((x) => x.classList.toggle("active", x === b));
        }));
        $("#launchMockBtn").addEventListener("click", startMockSession);

        loadMockSetupHistory();
    }

    async function loadMockSetupHistory() {
        const box = $("#mockSetupHistory");
        if (!box) return;
        try {
            const res = await api("/api/mock-interviews");
            const completed = (res.sessions || []).filter((x) => x.status === "completed").slice(0, 3);
            if (!completed.length) {
                box.innerHTML = `<span class="muted" style="font-size:0.84rem;">No completed sessions yet.</span>`;
                return;
            }
            box.innerHTML = completed.map((m) => `
                <div class="mini-row">
                    <div class="mini-row-main">
                        <strong>${esc(m.category)} (${m.questionCount}Q)</strong>
                        <span>${fmtDate(m.completedAt || m.startedAt)} &bull; ${m.overallScore}%</span>
                    </div>
                    <button class="btn btn-secondary btn-xs" data-setup-report="${m.id}">View</button>
                </div>
            `).join("");
            $$("[data-setup-report]").forEach((b) => b.addEventListener("click", () => openReportModal(Number(b.dataset.setupReport))));
        } catch {
            box.innerHTML = "";
        }
    }

    async function startMockSession() {
        const btn = $("#launchMockBtn");
        btn.disabled = true;
        btn.textContent = "Preparing questions...";
        try {
            const res = await api("/api/mock-interviews", {
                method: "POST",
                body: JSON.stringify(state.mockSetup)
            });
            state.mockReport = null;
            state.mockActive = {
                session: res.session,
                questions: res.questions,
                index: 0,
                answersByQid: {},
                timerSec: res.session.timeLimitSec || 0,
                timerHandle: null,
                startedAtMs: Date.now(),
                qStartedAtMs: Date.now(),
                showHint: false
            };
            renderMockActiveStage();
        } catch (err) {
            toast(err.message, "error");
            btn.disabled = false;
            btn.textContent = "Launch Live Mock Interview →";
        }
    }

    function stopMockTimer() {
        if (state.mockActive && state.mockActive.timerHandle) {
            clearInterval(state.mockActive.timerHandle);
            state.mockActive.timerHandle = null;
        }
    }

    function startQuestionTimer() {
        stopMockTimer();
        const ma = state.mockActive;
        if (!ma || !ma.session.timeLimitSec) return;
        ma.timerSec = ma.session.timeLimitSec;
        ma.timerHandle = setInterval(() => {
            if (!state.mockActive) { stopMockTimer(); return; }
            ma.timerSec--;
            const pill = $("#mockTimerPill");
            if (pill) {
                pill.textContent = fmtClock(ma.timerSec);
                pill.classList.toggle("warning", ma.timerSec <= 45 && ma.timerSec > 15);
                pill.classList.toggle("danger", ma.timerSec <= 15);
            }
            if (ma.timerSec <= 0) {
                stopMockTimer();
                toast("Time's up for this question! Submit your answer or skip to continue.", "info");
            }
        }, 1000);
    }

    function renderMockActiveStage() {
        const ma = state.mockActive;
        if (!ma) return;
        const q = ma.questions[ma.index];
        const total = ma.questions.length;
        const evalResult = ma.answersByQid[q.id];
        const progressPct = Math.round(((ma.index + (evalResult ? 1 : 0)) / total) * 100);
        const isLast = ma.index === total - 1;

        if (!evalResult && ma.session.timeLimitSec > 0 && !ma.timerHandle) {
            startQuestionTimer();
        }

        $("#view-mock").innerHTML = `
            <div class="mock-stage">
                <div class="mock-hud">
                    <div style="display:flex;align-items:center;gap:14px;flex-wrap:wrap;">
                        <strong>Question ${ma.index + 1} of ${total}</strong>
                        <span class="badge badge-cat">${esc(q.category)}</span>
                        <span class="badge ${diffBadgeClass(q.difficulty)}">${esc(q.difficulty)}</span>
                    </div>
                    <div style="display:flex;align-items:center;gap:10px;">
                        ${ma.session.timeLimitSec > 0
                            ? `<span id="mockTimerPill" class="timer-pill ${ma.timerSec <= 15 ? "danger" : ma.timerSec <= 45 ? "warning" : ""}">${fmtClock(ma.timerSec)}</span>`
                            : `<span class="badge badge-sky">Untimed Mode</span>`}
                        <button class="btn btn-secondary btn-xs" id="abortMockBtn">Exit</button>
                    </div>
                </div>

                <div class="progress-track"><div class="progress-fill accent" style="width:${progressPct}%"></div></div>

                <div class="mock-question-card">
                    <div>
                        <p class="muted" style="font-size:0.8rem;text-transform:uppercase;letter-spacing:0.05em;margin-bottom:6px;">Interviewer Prompt</p>
                        <h2 style="font-size:1.18rem;margin-bottom:8px;">${esc(q.title)}</h2>
                        <p class="mock-prompt">${esc(q.prompt)}</p>
                    </div>

                    ${!evalResult ? `
                        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
                            <button type="button" class="btn btn-soft btn-xs" id="toggleHintBtn">${ma.showHint ? "Hide Hint" : "Need a Hint?"}</button>
                            <span class="muted" id="mockWordCount" style="font-size:0.8rem;">0 words (target: 45–120)</span>
                        </div>
                        ${ma.showHint && q.hintPoints && q.hintPoints.length ? `
                            <div class="followup-box"><strong>Hint — start by discussing:</strong> ${esc(q.hintPoints[0])}</div>
                        ` : ""}
                        <textarea id="mockAnswerInput" class="mock-textarea" placeholder="Structure your answer clearly:&#10;1. Core concept / definition&#10;2. How it works internally&#10;3. Time/space complexity or trade-offs&#10;4. Real-world example or edge case"></textarea>
                        <div style="display:flex;justify-content:space-between;gap:12px;flex-wrap:wrap;">
                            <button type="button" class="btn btn-secondary" id="skipQBtn">Skip Question</button>
                            <button type="button" class="btn btn-primary" id="submitAnswerBtn">Submit &amp; Evaluate Answer</button>
                        </div>
                    ` : renderInlineEvaluation(evalResult, isLast)}
                </div>
            </div>
        `;

        $("#abortMockBtn").addEventListener("click", () => {
            if (!confirm("Leave this mock interview? Completed answers are saved.")) return;
            stopMockTimer();
            state.mockActive = null;
            renderMockSetupScreen();
        });

        if (!evalResult) {
            const ta = $("#mockAnswerInput");
            ta.addEventListener("input", () => {
                const words = ta.value.trim() ? ta.value.trim().split(/\s+/).length : 0;
                $("#mockWordCount").textContent = `${words} ${words === 1 ? "word" : "words"} (target: 45–120)`;
            });
            $("#toggleHintBtn").addEventListener("click", () => {
                ma.showHint = !ma.showHint;
                const draft = ta.value;
                renderMockActiveStage();
                const restored = $("#mockAnswerInput");
                if (restored) { restored.value = draft; restored.dispatchEvent(new Event("input")); }
            });
            $("#skipQBtn").addEventListener("click", () => submitMockAnswer(q, "", true));
            $("#submitAnswerBtn").addEventListener("click", () => {
                const text = ta.value.trim();
                if (text.length < 5) {
                    toast("Write a short explanation first, or click Skip Question.", "error");
                    ta.focus();
                    return;
                }
                submitMockAnswer(q, text, false);
            });
        } else {
            $("#nextMockQBtn").addEventListener("click", async () => {
                if (isLast) {
                    await completeMockSession();
                } else {
                    ma.index++;
                    ma.showHint = false;
                    ma.qStartedAtMs = Date.now();
                    ma.timerSec = ma.session.timeLimitSec || 0;
                    renderMockActiveStage();
                }
            });
        }
    }

    function renderInlineEvaluation(ev, isLast) {
        return `
            <div class="eval-card">
                <div class="eval-header">
                    <div style="display:flex;align-items:center;gap:14px;">
                        <div class="score-circle ${scoreTone(ev.score)}">${ev.score}</div>
                        <div>
                            <strong style="font-size:1.02rem;display:block;">${ev.skipped ? "Question Skipped" : ev.score >= 80 ? "Strong Answer!" : ev.score >= 55 ? "Good Foundation" : "Keep Refining"}</strong>
                            <span class="muted" style="font-size:0.83rem;">Concept coverage: ${ev.conceptScore}/70 &bull; Structure &amp; depth: ${ev.structureScore}/30</span>
                        </div>
                    </div>
                    <button type="button" class="btn btn-primary" id="nextMockQBtn">${isLast ? "Finish & View Full Report →" : "Next Question →"}</button>
                </div>
                <p style="font-size:0.9rem;">${esc(ev.feedback)}</p>
                ${(ev.matchedPoints || []).length ? `
                    <div>
                        <small class="muted" style="font-weight:700;text-transform:uppercase;">Concepts Hit</small>
                        <div class="kp-grid" style="margin-top:6px;">
                            ${ev.matchedPoints.map((p) => `<span class="kp-chip hit">&#10003; ${esc(p)}</span>`).join("")}
                        </div>
                    </div>
                ` : ""}
                ${(ev.missedPoints || []).length ? `
                    <div>
                        <small class="muted" style="font-weight:700;text-transform:uppercase;">Missed Key Points</small>
                        <div class="kp-grid" style="margin-top:6px;">
                            ${ev.missedPoints.map((p) => `<span class="kp-chip miss">&#10007; ${esc(p)}</span>`).join("")}
                        </div>
                    </div>
                ` : ""}
                <div class="info-box">
                    <strong>Model Answer:</strong><br>${esc(ev.idealAnswer)}
                </div>
            </div>
        `;
    }

    async function submitMockAnswer(question, text, skipped) {
        const ma = state.mockActive;
        stopMockTimer();
        const elapsed = Math.max(1, Math.round((Date.now() - ma.qStartedAtMs) / 1000));
        try {
            const res = await api(`/api/mock-interviews/${ma.session.id}/answers`, {
                method: "POST",
                body: JSON.stringify({
                    questionId: question.id,
                    userAnswer: text,
                    skipped,
                    timeSpentSec: elapsed
                })
            });
            ma.answersByQid[question.id] = res.evaluation;
            renderMockActiveStage();
        } catch (err) {
            toast(err.message, "error");
        }
    }

    async function completeMockSession() {
        const ma = state.mockActive;
        stopMockTimer();
        const totalDur = Math.max(1, Math.round((Date.now() - ma.startedAtMs) / 1000));
        try {
            const res = await api(`/api/mock-interviews/${ma.session.id}/complete`, {
                method: "POST",
                body: JSON.stringify({ totalDurationSec: totalDur })
            });
            state.mockActive = null;
            state.mockReport = res;
            toast(`Mock complete! Overall score: ${res.session.overallScore}%`, "success");
            renderMockReportView();
        } catch (err) {
            toast(err.message, "error");
        }
    }

    function renderMockReportView() {
        const { session, answers } = state.mockReport;
        $("#view-mock").innerHTML = `
            <div class="mock-stage">
                <div class="card" style="display:flex;align-items:center;justify-content:space-between;gap:20px;flex-wrap:wrap;">
                    <div style="display:flex;align-items:center;gap:18px;">
                        <div class="score-circle ${scoreTone(session.overallScore)}" style="width:74px;height:74px;font-size:1.45rem;">${session.overallScore}%</div>
                        <div>
                            <span class="badge badge-cat" style="margin-bottom:6px;">${esc(session.category)} &bull; ${esc(session.difficulty)}</span>
                            <h2 style="font-size:1.4rem;">Grade: ${esc(session.grade)}</h2>
                            <p class="muted" style="font-size:0.88rem;max-width:560px;margin-top:4px;">${esc(session.summaryFeedback)}</p>
                        </div>
                    </div>
                    <div style="display:flex;gap:10px;flex-wrap:wrap;">
                        <button class="btn btn-secondary" id="reportGoProgressBtn">View Progress</button>
                        <button class="btn btn-primary" id="reportNewMockBtn">Start Another Mock</button>
                    </div>
                </div>
                ${buildScorecardAnswersHtml(answers)}
            </div>
        `;
        $("#reportGoProgressBtn").addEventListener("click", () => { state.mockReport = null; navigate("progress"); });
        $("#reportNewMockBtn").addEventListener("click", () => { state.mockReport = null; renderMockSetupScreen(); });
    }

    function buildScorecardAnswersHtml(answers) {
        return (answers || []).map((a, idx) => `
            <div class="card" style="display:flex;flex-direction:column;gap:12px;">
                <div class="eval-header">
                    <div>
                        <span class="badge badge-cat">Q${idx + 1} &bull; ${esc(a.category || "")}</span>
                        <h3 style="margin-top:6px;">${esc(a.questionTitle || "Interview Question")}</h3>
                    </div>
                    <div style="display:flex;align-items:center;gap:10px;">
                        <span class="muted" style="font-size:0.78rem;">${fmtDuration(a.timeSpentSec)}</span>
                        <div class="score-circle ${scoreTone(a.score)}" style="width:48px;height:48px;font-size:0.96rem;">${a.score}</div>
                    </div>
                </div>
                <p style="font-size:0.88rem;color:var(--text-muted);">${esc(a.prompt || "")}</p>
                <div class="grid-2">
                    <div class="info-box">
                        <strong>Your Answer:</strong><br>${a.skipped ? "<em>Skipped</em>" : esc(a.userAnswer || "")}
                    </div>
                    <div class="info-box">
                        <strong>Model Answer:</strong><br>${esc(a.idealAnswer || "")}
                    </div>
                </div>
                <p style="font-size:0.86rem;"><strong>Coach Feedback:</strong> ${esc(a.feedback || "")}</p>
                <div class="kp-grid">
                    ${(a.matchedPoints || []).map((p) => `<span class="kp-chip hit">&#10003; ${esc(p)}</span>`).join("")}
                    ${(a.missedPoints || []).map((p) => `<span class="kp-chip miss">&#10007; ${esc(p)}</span>`).join("")}
                </div>
            </div>
        `).join("");
    }

    async function openReportModal(sessionId) {
        const modal = $("#reportModal");
        const body = $("#reportModalBody");
        body.innerHTML = `<div class="empty-state"><span>Loading scorecard...</span></div>`;
        modal.classList.remove("hidden");
        try {
            const res = await api(`/api/mock-interviews/${sessionId}`);
            const s = res.session;
            $("#reportModalTitle").textContent = `${s.category} Mock Scorecard (${s.overallScore}%)`;
            body.innerHTML = `
                <div class="info-box">
                    <strong>${esc(s.grade)}</strong> &bull; ${fmtDate(s.completedAt || s.startedAt)} &bull; ${fmtDuration(s.totalDurationSec)}<br>
                    ${esc(s.summaryFeedback)}
                </div>
                ${buildScorecardAnswersHtml(res.answers)}
            `;
        } catch (err) {
            body.innerHTML = `<div class="alert alert-error">${esc(err.message)}</div>`;
        }
    }

    // ==================== VIEW 4: PROGRESS & ANALYTICS ====================
    async function loadProgress() {
        const el = $("#view-progress");
        try {
            const data = await api("/api/progress");
            state.progressData = data;
            renderProgress(data);
        } catch (err) {
            el.innerHTML = `<div class="card empty-state"><strong>Failed loading progress</strong><span>${esc(err.message)}</span></div>`;
        }
    }

    function renderProgress(p) {
        $("#view-progress").innerHTML = `
            <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;">
                <div>
                    <p class="muted" style="font-size:0.9rem;">Comprehensive snapshot of your mastery, mock performance trajectory, and consistency.</p>
                </div>
                <button class="btn btn-secondary btn-sm" id="exportCsvBtn">Export CSV Report</button>
            </div>

            <div class="grid-4">
                <div class="kpi-card">
                    <span class="kpi-label">Readiness Index</span>
                    <span class="kpi-value kpi-accent">${p.readinessScore}%</span>
                    <span class="kpi-sub">Weakest track: ${esc(p.weakestCategory)}</span>
                </div>
                <div class="kpi-card">
                    <span class="kpi-label">Completion Rate</span>
                    <span class="kpi-value kpi-emerald">${Math.round((p.masteredCount / Math.max(1, p.totalQuestions)) * 100)}%</span>
                    <span class="kpi-sub">${p.masteredCount} mastered / ${p.totalQuestions} total</span>
                </div>
                <div class="kpi-card">
                    <span class="kpi-label">Best Mock Score</span>
                    <span class="kpi-value">${p.completedMocks ? `${p.bestMockScore}%` : "—"}</span>
                    <span class="kpi-sub">Avg: ${p.completedMocks ? `${p.avgMockScore}%` : "—"} across ${p.completedMocks}</span>
                </div>
                <div class="kpi-card">
                    <span class="kpi-label">Bookmarked &amp; Review</span>
                    <span class="kpi-value kpi-amber">${p.bookmarkedCount}</span>
                    <span class="kpi-sub">${p.reviewCount} flagged for follow-up</span>
                </div>
            </div>

            <div class="grid-2">
                <div class="card">
                    <div class="card-header">
                        <div>
                            <h3>Mock Interview Score Trend</h3>
                            <p>Track score progression across completed mocks</p>
                        </div>
                    </div>
                    <div class="chart-box">${buildTrendLineSvg(p.scoreTrend || [])}</div>
                </div>
                <div class="card">
                    <div class="card-header">
                        <div>
                            <h3>Mastery by Difficulty</h3>
                            <p>Progress across Easy, Medium, and Hard problems</p>
                        </div>
                    </div>
                    <div class="mastery-list">
                        ${(p.difficultyBreakdown || []).map((d) => `
                            <div class="mastery-item">
                                <div class="mastery-row">
                                    <strong>${esc(d.difficulty)}</strong>
                                    <span>${d.mastered}/${d.total} mastered (${d.percent}%) &bull; ${d.review} review</span>
                                </div>
                                <div class="progress-track">
                                    <div class="progress-fill ${d.difficulty === "Easy" ? "emerald" : d.difficulty === "Hard" ? "rose" : "amber"}" style="width:${d.percent}%"></div>
                                </div>
                            </div>
                        `).join("")}
                    </div>
                </div>
            </div>

            <div class="card">
                <div class="card-header">
                    <div>
                        <h3>14-Day Practice Consistency</h3>
                        <p>Daily count of mastered questions, reviews, notes, and mock interviews</p>
                    </div>
                    <span class="badge badge-sky">${p.streakDays}-day streak</span>
                </div>
                <div class="heatmap-grid">
                    ${(p.heatmap || []).map((cell) => {
                        const lvl = cell.count >= 4 ? "l3" : cell.count >= 2 ? "l2" : cell.count >= 1 ? "l1" : "";
                        return `<div class="heat-cell ${lvl}" title="${esc(cell.date)}: ${cell.count} activities"><strong>${cell.count}</strong><span>${esc(cell.dayLabel)}</span></div>`;
                    }).join("")}
                </div>
            </div>

            <div class="card">
                <div class="card-header">
                    <div>
                        <h3>Category Mastery Matrix</h3>
                        <p>Pinpoint which interview topics deserve your next mock session</p>
                    </div>
                </div>
                <div class="table-wrap">
                    <table class="data-table">
                        <thead>
                            <tr><th>Track</th><th>Mastered</th><th>Needs Review</th><th>Mastery %</th><th>Avg Mock Score</th><th>Action</th></tr>
                        </thead>
                        <tbody>
                            ${(p.categoryMastery || []).map((c) => `
                                <tr>
                                    <td><strong>${esc(c.category)}</strong></td>
                                    <td>${c.mastered} / ${c.total}</td>
                                    <td>${c.review}</td>
                                    <td>
                                        <span class="badge ${c.masteryPercent >= 70 ? "badge-mastered" : c.masteryPercent >= 35 ? "badge-medium" : "badge-hard"}">${c.masteryPercent}%</span>
                                    </td>
                                    <td>${c.avgScore ? `${c.avgScore}%` : "—"}</td>
                                    <td><button class="btn btn-soft btn-xs" data-prog-mock="${esc(c.category)}">Practice</button></td>
                                </tr>
                            `).join("")}
                        </tbody>
                    </table>
                </div>
            </div>

            <div class="grid-2">
                <div class="card">
                    <div class="card-header">
                        <h3>Mock Interview History</h3>
                    </div>
                    ${(p.allMocks || []).length ? `
                        <div class="table-wrap">
                            <table class="data-table">
                                <thead><tr><th>Date</th><th>Track</th><th>Score</th><th>Grade</th><th></th></tr></thead>
                                <tbody>
                                    ${p.allMocks.map((m) => `
                                        <tr>
                                            <td>${fmtDate(m.completedAt || m.startedAt)}</td>
                                            <td>${esc(m.category)} (${m.questionCount}Q)</td>
                                            <td><strong>${m.overallScore}%</strong></td>
                                            <td>${esc(m.grade)}</td>
                                            <td style="text-align:right;white-space:nowrap;">
                                                <button class="btn btn-secondary btn-xs" data-prog-report="${m.id}">Report</button>
                                                <button class="btn btn-danger-soft btn-xs" data-del-mock="${m.id}" title="Delete session">&times;</button>
                                            </td>
                                        </tr>
                                    `).join("")}
                                </tbody>
                            </table>
                        </div>
                    ` : `<div class="empty-state"><strong>No completed mocks yet</strong></div>`}
                </div>

                <div class="card">
                    <div class="card-header"><h3>Recent Activity Feed</h3></div>
                    <div class="list-stack" style="max-height:330px;overflow-y:auto;">
                        ${(p.recentActivity || []).length ? p.recentActivity.map((a) => `
                            <div class="mini-row">
                                <div class="mini-row-main">
                                    <strong>${esc(a.detail || a.activityType)}</strong>
                                    <span>${esc(a.activityDate)} &bull; ${esc(a.activityType.replace(/_/g, " "))}</span>
                                </div>
                                ${a.score !== null && a.score !== undefined ? `<span class="badge badge-sky">${a.score}%</span>` : ""}
                            </div>
                        `).join("") : `<div class="empty-state"><span>No activity logged yet.</span></div>`}
                    </div>
                </div>
            </div>
        `;

        $("#exportCsvBtn").addEventListener("click", exportCsvReport);
        $$("[data-prog-mock]").forEach((b) => b.addEventListener("click", () => {
            state.mockSetup.category = b.dataset.progMock;
            state.mockActive = null;
            state.mockReport = null;
            navigate("mock");
        }));
        $$("[data-prog-report]").forEach((b) => b.addEventListener("click", () => openReportModal(Number(b.dataset.progReport))));
        $$("[data-del-mock]").forEach((b) => b.addEventListener("click", async () => {
            if (!confirm("Delete this mock interview record permanently?")) return;
            try {
                await api(`/api/mock-interviews/${b.dataset.delMock}`, { method: "DELETE" });
                toast("Mock session deleted.", "success");
                await loadProgress();
            } catch (err) {
                toast(err.message, "error");
            }
        }));
    }

    function buildTrendLineSvg(trend) {
        if (!trend.length) {
            return `<div class="empty-state" style="padding:26px;"><span>Complete a mock interview to see your score trajectory.</span></div>`;
        }
        const w = 480, h = 190, padL = 38, padR = 20, padT = 20, padB = 32;
        const plotW = w - padL - padR;
        const plotH = h - padT - padB;
        const pts = trend.map((t, i) => {
            const x = trend.length === 1 ? padL + plotW / 2 : padL + (i / (trend.length - 1)) * plotW;
            const y = padT + ((100 - t.score) / 100) * plotH;
            return { x, y, ...t };
        });
        const grid = [0, 25, 50, 75, 100].map((v) => {
            const y = padT + ((100 - v) / 100) * plotH;
            return `
                <line x1="${padL}" y1="${y}" x2="${w - padR}" y2="${y}" stroke="var(--border)" stroke-dasharray="3 3"/>
                <text x="${padL - 8}" y="${y + 4}" text-anchor="end" font-size="10" fill="var(--text-soft)">${v}</text>
            `;
        }).join("");
        const poly = pts.length > 1
            ? `<polyline fill="none" stroke="#4f46e5" stroke-width="3" stroke-linejoin="round" stroke-linecap="round" points="${pts.map((p) => `${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(" ")}"/>`
            : "";
        const dots = pts.map((p) => `
            <g>
                <circle cx="${p.x.toFixed(1)}" cy="${p.y.toFixed(1)}" r="5.5" fill="#fff" stroke="#4f46e5" stroke-width="2.5">
                    <title>${esc(p.label)} (${esc(p.category)}): ${p.score}%</title>
                </circle>
                <text x="${p.x.toFixed(1)}" y="${(p.y - 11).toFixed(1)}" text-anchor="middle" font-size="10.5" font-weight="700" fill="var(--text)">${p.score}%</text>
                <text x="${p.x.toFixed(1)}" y="${h - 10}" text-anchor="middle" font-size="10" fill="var(--text-soft)">${esc(p.label)}</text>
            </g>
        `).join("");
        return `<svg class="svg-chart" viewBox="0 0 ${w} ${h}" role="img" aria-label="Mock interview score trend">${grid}${poly}${dots}</svg>`;
    }

    async function exportCsvReport() {
        try {
            const headers = {};
            if (state.token) headers["Authorization"] = `Bearer ${state.token}`;
            const res = await fetch("/api/progress/export", { credentials: "same-origin", headers });
            if (!res.ok) throw new Error("Export failed");
            const blob = await res.blob();
            const url = URL.createObjectURL(blob);
            const a = document.createElement("a");
            a.href = url;
            a.download = "interview-mentor-progress.csv";
            document.body.appendChild(a);
            a.click();
            a.remove();
            URL.revokeObjectURL(url);
            toast("CSV report downloaded!", "success");
        } catch (err) {
            toast(err.message, "error");
        }
    }

    document.addEventListener("DOMContentLoaded", init);
})();
