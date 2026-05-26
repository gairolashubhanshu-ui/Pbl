// App State Management (Authentication Bypassed)
const token = "default-token";
const username = "admin";

// Set profile username on load
window.addEventListener("DOMContentLoaded", () => {
    const profileEl = document.getElementById("profileUsername");
    if (profileEl) {
        profileEl.innerText = username;
    }
});

// Global Variables
let allTasks = [];
let activeFilter = 'all';
let alertedTasks = new Set(); // Prevent double notification for same task during session

// Calendar View State
let currentMonth = new Date().getMonth();
let currentYear = new Date().getFullYear();
let calendarNotes = {};
let activeModalDate = "";

// Focus Area Timer State
let timerMode = 'stopwatch'; // stopwatch or pomodoro
let focusTimer = null;
let focusTimeLeft = 25 * 60;
let stopwatchTime = 0;
let isTimerRunning = false;
let totalFocusMinutes = 0;
let focusTasksCompleted = 0;
let taskElapsedTime = 0;
let unsavedFocusTime = 0;
let currentFocusedTaskName = "";
let focusHistory = [];

// Init on load
window.addEventListener("DOMContentLoaded", () => {
    // Ask browser notifications permission
    if (window.Notification && Notification.permission === "default") {
        Notification.requestPermission();
    }

    // Set interval to check deadlines every 60 seconds
    setInterval(checkDeadlinesAndAlerts, 60000);

    loadTasks();
});

// ==========================================
// AUTHENTICATED FETCH WRAPPER
// ==========================================
function fetchWithAuth(url, options = {}) {
    if (!options.headers) {
        options.headers = {};
    }
    options.headers["Authorization"] = `Bearer ${token}`;
    return fetch(url, options);
}

function handleLogout() {
    // Authentication bypassed
}

// ==========================================
// SOUND ALERTS SYSTEM (Web Audio API)
// ==========================================
function playAlertSound(type) {
    try {
        const ctx = new (window.AudioContext || window.webkitAudioContext)();
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.connect(gain);
        gain.connect(ctx.destination);

        if (type === 'complete') {
            // Double Chime
            osc.frequency.setValueAtTime(523.25, ctx.currentTime); // C5
            gain.gain.setValueAtTime(0.08, ctx.currentTime);
            osc.start();
            osc.frequency.setValueAtTime(659.25, ctx.currentTime + 0.1); // E5
            gain.gain.setValueAtTime(0.08, ctx.currentTime + 0.1);
            gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.35);
            osc.stop(ctx.currentTime + 0.4);
        } else if (type === 'pomodoro') {
            // Alarm Beep
            osc.frequency.setValueAtTime(987.77, ctx.currentTime); // B5
            gain.gain.setValueAtTime(0.1, ctx.currentTime);
            osc.start();
            gain.gain.setValueAtTime(0.001, ctx.currentTime + 0.08);
            gain.gain.setValueAtTime(0.1, ctx.currentTime + 0.12);
            gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.28);
            osc.stop(ctx.currentTime + 0.3);
        } else if (type === 'deadline') {
            // Warning Warning
            osc.frequency.setValueAtTime(587.33, ctx.currentTime); // D5
            gain.gain.setValueAtTime(0.08, ctx.currentTime);
            osc.start();
            osc.frequency.setValueAtTime(440.00, ctx.currentTime + 0.15); // A4
            gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.45);
            osc.stop(ctx.currentTime + 0.5);
        }
    } catch (e) {
        console.warn("Sound alerts failed: Web Audio blocked or unsupported.", e);
    }
}

// ==========================================
// NOTIFICATIONS ENGINE
// ==========================================
function showBrowserNotification(title, message) {
    if (window.Notification && Notification.permission === "granted") {
        new Notification(title, { body: message, icon: "🎯" });
    }
}

function checkDeadlinesAndAlerts() {
    if (allTasks.length === 0) return;
    const now = new Date();
    const oneDayMs = 24 * 60 * 60 * 1000;

    allTasks.forEach(task => {
        if (task.status === "Done") return;

        if (task.deadline) {
            const d = new Date(task.deadline);
            const diffTime = d - now;

            // 1. Deadline within 24 hours alert
            if (diffTime > 0 && diffTime <= oneDayMs) {
                if (!alertedTasks.has(task.name + "_due")) {
                    alertedTasks.add(task.name + "_due");
                    showBrowserNotification("Upcoming Deadline", `⚠ Task '${task.name}' is due tomorrow.`);
                    playAlertSound('deadline');
                }
            }

            // 2. Overdue alert
            if (diffTime < 0) {
                if (!alertedTasks.has(task.name + "_overdue")) {
                    alertedTasks.add(task.name + "_overdue");
                    showBrowserNotification("Task Overdue", `🚨 Task '${task.name}' is overdue.`);
                    playAlertSound('deadline');
                }
            }
        }
    });
}

// ==========================================
// CORE DATA INTERACTIVE PIPELINE
// ==========================================
function loadTasks() {
    return fetchWithAuth("/getTasks")
        .then(res => res.json())
        .then(data => {
            allTasks = data;
            return fetchWithAuth("/getNotes")
                .then(res => res.json())
                .then(notes => {
                    calendarNotes = notes;
                    renderTable();
                    checkDeadlinesAndAlerts(); // Check deadlines on load
                });
        })
        .catch(e => console.error("Error loading task data:", e));
}

function setFilter(filterType, element) {
    activeFilter = filterType;
    
    document.querySelectorAll('.nav-item').forEach(el => el.classList.remove('active'));
    element.classList.add('active');
    
    const titles = {
        'all': 'Task Inbox',
        'pending': 'Pending Work',
        'focus': '🎯 Focus Arena',
        'calendar': '📅 Calendar Workspace',
        'analytics': '📊 Insights Dashboard',
        'exports': '💾 Export Reports'
    };
    document.getElementById('viewTitle').innerText = titles[filterType] || 'Task Inbox';
    
    renderTable();
}

function renderTable() {
    const tbody = document.getElementById("tBody");
    if (!tbody) return;
    tbody.innerHTML = "";
    
    let doneCount = 0; 
    let pendingCount = 0;

    allTasks.forEach(task => {
        if (task.status === "Done") { doneCount++; } 
        else { pendingCount++; }
    });
    
    document.getElementById("sTotal").innerText = allTasks.length;
    document.getElementById("sPend").innerText = pendingCount;
    document.getElementById("sDone").innerText = doneCount;

    const isAnalytics = (activeFilter === 'analytics');
    const isFocus = (activeFilter === 'focus');
    const isCalendar = (activeFilter === 'calendar');
    const isExports = (activeFilter === 'exports');
    
    // Hide controls accordingly
    document.getElementById('taskInputDock').style.display = (isAnalytics || isFocus || isCalendar || isExports) ? 'none' : 'flex';
    document.getElementById('taskListContainer').style.display = (isAnalytics || isFocus || isCalendar || isExports) ? 'none' : 'block';
    document.getElementById('analyticsContainer').style.display = isAnalytics ? 'block' : 'none';
    document.getElementById('focusContainer').style.display = isFocus ? 'block' : 'none';
    document.getElementById('calendarContainer').style.display = isCalendar ? 'block' : 'none';
    document.getElementById('exportsContainer').style.display = isExports ? 'block' : 'none';

    if (isAnalytics) {
        loadAnalyticsAndCharts();
        return;
    }

    if (isFocus) {
        initFocusMode();
        return;
    }

    if (isCalendar) {
        renderCalendar();
        return;
    }

    if (isExports) {
        return;
    }

    let displayData = [...allTasks].filter(task => {
        if (activeFilter === 'all') return true;
        if (activeFilter === 'pending') return task.status !== 'Done';
        return true;
    });

    if (displayData.length === 0) {
        let emptyRow = document.createElement("tr");
        emptyRow.innerHTML = `<td colspan="7" style="text-align: center; color: var(--text-secondary);">No tasks match this filter.</td>`;
        tbody.appendChild(emptyRow);
        return;
    }

    displayData.forEach(task => {
        let tr = document.createElement("tr");
        if (task.status === "Done") tr.classList.add("row-done"); 

        let priLabel = "Low"; let priClass = "pri-low";
        if (task.priority === 1) { priLabel = "High"; priClass = "pri-high"; }
        else if (task.priority === 2) { priLabel = "Medium"; priClass = "pri-medium"; }
        
        let statClass = "stat-pending";
        if (task.status === 'Done') statClass = "stat-done";
        if (task.status === 'Overdue') statClass = "stat-overdue";

        let badgeHtml = `<span class="badge ${priClass}">${priLabel}</span>`;
        let statHtml = `<span class="badge ${statClass}">${task.status}</span>`;
        let catHtml = task.category ? `<span class="cat-tag">${task.category}</span>` : '';

        let durationStr = '—';
        if (task.focusTime && task.focusTime > 0) {
            let m = Math.floor(task.focusTime / 60);
            let s = task.focusTime % 60;
            durationStr = m > 0 ? `${m}m ${s}s` : `${s}s`;
        }

        let focusBtnHtml = task.status !== 'Done' ? 
            `<button class="focus-inline-btn" onclick="event.stopPropagation(); startFocusForTask('${task.name.replace(/'/g, "\\'")}')" title="Start Focus Session">🎯 Focus</button>` : '';

        tr.innerHTML = `
            <td>
                <input type="checkbox" onchange="markDone('${task.name.replace(/'/g, "\\'")}')" 
                    ${task.status === 'Done' ? 'checked' : ''}>
            </td>
            <td class="task-name" ondblclick="editTask('${task.name.replace(/'/g, "\\'")}')" title="Double click to edit">${task.name} ${catHtml}</td>
            <td>${badgeHtml}</td>
            <td class="deadline-text">${task.deadline || '—'}</td>
            <td style="font-weight: 600; color: var(--accent);">⏱️ ${durationStr}</td>
            <td>${statHtml}</td>
            <td>
                <div style="display: flex; gap: 8px; align-items: center;">
                    ${focusBtnHtml}
                    <button class="delete-btn" onclick="event.stopPropagation(); deleteTask('${task.name.replace(/'/g, "\\'")}')">Delete</button>
                </div>
            </td>
        `;
        tbody.appendChild(tr);
    });
}

function addTask() {
    let n = document.getElementById("tName").value;
    let p = document.getElementById("tPri").value;
    let d = document.getElementById("tDate").value;
    let c = document.getElementById("tCat").value;
    
    if (!n) return alert("Task name is required!");

    let payload = `{"name":"${n}","priority":${p},"deadline":"${d}","category":"${c}"}`;
    
    fetchWithAuth("/addTask", {
        method: "POST",
        body: payload
    }).then(() => {
        document.getElementById("tName").value = '';
        document.getElementById("tCat").value = '';
        document.getElementById("tDate").value = '';
        document.getElementById("tPri").value = '3';
        loadTasks();
    });
}

function markDone(taskName) {
    fetchWithAuth("/markDone", {
        method: "POST",
        body: taskName
    }).then(() => {
        playAlertSound('complete');
        loadTasks();
    });
}

function editTask(taskName) {
    let newName = prompt(`Edit task name:\n\nCurrent: ${taskName}`, taskName);
    if (newName && newName.trim() !== "" && newName.trim() !== taskName) {
        let payload = `{"oldName":"${taskName}","newName":"${newName.trim()}"}`;
        fetchWithAuth("/editTask", {
            method: "POST",
            body: payload
        }).then(() => loadTasks());
    }
}

function deleteTask(taskName) {
    if (confirm(`Are you sure you want to delete "${taskName}"?`)) {
        fetchWithAuth("/deleteTask", {
            method: "POST",
            body: taskName
        }).then(() => loadTasks());
    }
}

// ==========================================
// FOCUS MODE WORKSPACE LOGIC
// ==========================================
function initFocusMode() {
    const select = document.getElementById("focusTaskSelect");
    if (!select) return;
    const valBefore = select.value;
    select.innerHTML = '<option value="">-- Choose a task to focus on --</option>';
    
    const pendingTasks = allTasks.filter(t => t.status !== 'Done');
    pendingTasks.forEach(task => {
        const opt = document.createElement("option");
        opt.value = task.name;
        opt.innerText = task.name;
        select.appendChild(opt);
    });

    if (valBefore && pendingTasks.some(t => t.name === valBefore)) {
        select.value = valBefore;
    } else {
        updateFocusTask();
    }

    // Set totals
    let totalMins = 0;
    allTasks.forEach(t => {
        if (t.focusTime) {
            totalMins += Math.floor(t.focusTime / 60);
        }
    });
    document.getElementById("statTotalFocusTime").innerText = totalMins;
}

function startFocusForTask(taskName) {
    const focusNavItem = Array.from(document.querySelectorAll('.nav-menu .nav-item')).find(el => el.textContent.includes('Focus Arena'));
    if (focusNavItem) {
        setFilter('focus', focusNavItem);
    }
    
    const select = document.getElementById("focusTaskSelect");
    if (select) {
        select.value = taskName;
        updateFocusTask();
    }
    
    if (!isTimerRunning) {
        toggleTimer();
    }
}

function updateFocusTask() {
    const select = document.getElementById("focusTaskSelect");
    if (!select) return;
    const selectedName = select.value;
    
    if (currentFocusedTaskName && currentFocusedTaskName !== selectedName) {
        saveAccumulatedTimeForTask(currentFocusedTaskName);
    }
    
    currentFocusedTaskName = selectedName;
    const display = document.getElementById("focusedTaskDisplay");

    if (!selectedName) {
        const nameEl = document.getElementById("fTaskName");
        if (nameEl) nameEl.innerText = "No Task Selected";
        const priEl = document.getElementById("fTaskPri");
        if (priEl) priEl.style.display = "none";
        const catEl = document.getElementById("fTaskCat");
        if (catEl) catEl.style.display = "none";
        const elapsedEl = document.getElementById("fTaskTimeElapsed");
        if (elapsedEl) elapsedEl.innerText = "⏱️ Session: 00:00 (Total: 0s)";
        if (display) display.classList.remove("active");
        return;
    }

    const task = allTasks.find(t => t.name === selectedName);
    if (task) {
        const nameEl = document.getElementById("fTaskName");
        if (nameEl) nameEl.innerText = task.name;
        
        let priLabel = "Low"; let priClass = "pri-low";
        if (task.priority === 1) { priLabel = "High"; priClass = "pri-high"; }
        else if (task.priority === 2) { priLabel = "Medium"; priClass = "pri-medium"; }

        const priEl = document.getElementById("fTaskPri");
        if (priEl) {
            priEl.innerText = priLabel;
            priEl.className = `badge ${priClass}`;
            priEl.style.display = "inline-block";
        }

        const catEl = document.getElementById("fTaskCat");
        if (catEl) {
            if (task.category) {
                catEl.innerText = task.category;
                catEl.style.display = "inline-block";
            } else {
                catEl.style.display = "none";
            }
        }

        taskElapsedTime = 0;
        unsavedFocusTime = 0;
        updateFocusTaskDisplayTime(task);

        if (display) display.classList.add("active");
    }
}

function saveAccumulatedTimeForTask(taskName) {
    if (taskName && unsavedFocusTime > 0) {
        const timeToSend = unsavedFocusTime;
        unsavedFocusTime = 0;
        
        fetchWithAuth("/updateFocusTime", {
            method: "POST",
            body: `{"name":"${taskName}","focusTime":${timeToSend}}`
        }).then(() => {
            const task = allTasks.find(t => t.name === taskName);
            if (task) {
                task.focusTime = (task.focusTime || 0) + timeToSend;
            }
            if (currentFocusedTaskName === taskName) {
                updateFocusTaskDisplayTime(task);
            }
        });
    }
}

function updateFocusTaskDisplayTime(task) {
    const elapsedEl = document.getElementById("fTaskTimeElapsed");
    if (!elapsedEl) return;
    
    let sessMins = Math.floor(taskElapsedTime / 60);
    let sessSecs = taskElapsedTime % 60;
    let sessStr = `${sessMins.toString().padStart(2, '0')}:${sessSecs.toString().padStart(2, '0')}`;
    
    let totalSecs = (task.focusTime || 0) + unsavedFocusTime;
    let totMins = Math.floor(totalSecs / 60);
    let totSecs = totalSecs % 60;
    let totStr = totMins > 0 ? `${totMins}m ${totSecs}s` : `${totSecs}s`;
    
    elapsedEl.innerText = `⏱️ Session: ${sessStr} (Total: ${totStr})`;
}

function setTimerMode(mode, btn) {
    if (isTimerRunning) {
        toggleTimer();
    }
    timerMode = mode;
    
    const swBtn = document.getElementById('modeStopwatchBtn');
    const pomBtn = document.getElementById('modePomodoroBtn');
    if (swBtn) swBtn.classList.toggle('active', mode === 'stopwatch');
    if (pomBtn) pomBtn.classList.toggle('active', mode === 'pomodoro');
    
    const presets = document.getElementById('pomodoroPresets');
    if (presets) presets.style.display = mode === 'pomodoro' ? 'flex' : 'none';
    
    resetTimer();
}

function setTimerPreset(mins, btn) {
    document.querySelectorAll('#pomodoroPresets .preset-btn').forEach(el => el.classList.remove('active'));
    btn.classList.add('active');

    if (isTimerRunning) {
        toggleTimer();
    }
    focusTimeLeft = mins * 60;
    updateTimerDisplay();
}

function updateTimerDisplay() {
    let mins = 0; let secs = 0;
    if (timerMode === 'pomodoro') {
        mins = Math.floor(focusTimeLeft / 60);
        secs = focusTimeLeft % 60;
    } else {
        mins = Math.floor(stopwatchTime / 60);
        secs = stopwatchTime % 60;
    }
    const clock = document.getElementById("timerClock");
    if (clock) {
        clock.innerText = `${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`;
    }
}

function toggleTimer() {
    const btn = document.querySelector(".play-btn");

    if (isTimerRunning) {
        clearInterval(focusTimer);
        isTimerRunning = false;
        if (btn) {
            btn.innerText = "Start";
            btn.classList.remove("paused");
        }
        saveAccumulatedTimeForTask(currentFocusedTaskName);
    } else {
        isTimerRunning = true;
        if (btn) {
            btn.innerText = "Pause";
            btn.classList.add("paused");
        }

        focusTimer = setInterval(() => {
            if (timerMode === 'pomodoro') {
                if (focusTimeLeft > 0) {
                    focusTimeLeft--;
                    updateTimerDisplay();
                    
                    if (focusTimeLeft % 60 === 0) {
                        totalFocusMinutes++;
                        const sTime = document.getElementById("statFocusTime");
                        if (sTime) sTime.innerText = totalFocusMinutes;
                    }

                    if (currentFocusedTaskName) {
                        taskElapsedTime++;
                        unsavedFocusTime++;
                        const task = allTasks.find(t => t.name === currentFocusedTaskName);
                        if (task) {
                            updateFocusTaskDisplayTime(task);
                        }
                    }
                } else {
                    clearInterval(focusTimer);
                    isTimerRunning = false;
                    if (btn) {
                        btn.innerText = "Start";
                        btn.classList.remove("paused");
                    }
                    playAlertSound('pomodoro');
                    showBrowserNotification("Pomodoro Complete", "✅ Pomodoro completed. Take a break.");
                    saveAccumulatedTimeForTask(currentFocusedTaskName);
                }
            } else {
                stopwatchTime++;
                updateTimerDisplay();
                
                if (stopwatchTime % 60 === 0) {
                    totalFocusMinutes++;
                    const sTime = document.getElementById("statFocusTime");
                    if (sTime) sTime.innerText = totalFocusMinutes;
                }

                if (currentFocusedTaskName) {
                    taskElapsedTime++;
                    unsavedFocusTime++;
                    const task = allTasks.find(t => t.name === currentFocusedTaskName);
                    if (task) {
                        updateFocusTaskDisplayTime(task);
                    }
                }
            }
        }, 1000);
    }
}

function resetTimer() {
    if (isTimerRunning) {
        toggleTimer();
    }
    saveAccumulatedTimeForTask(currentFocusedTaskName);
    if (timerMode === 'pomodoro') {
        const activePreset = document.querySelector('#pomodoroPresets .preset-btn.active');
        if (activePreset) {
            if (activePreset.innerText.includes("25m")) focusTimeLeft = 25 * 60;
            else if (activePreset.innerText.includes("5m")) focusTimeLeft = 5 * 60;
            else if (activePreset.innerText.includes("15m")) focusTimeLeft = 15 * 60;
        } else {
            focusTimeLeft = 25 * 60;
        }
    } else {
        stopwatchTime = 0;
    }
    taskElapsedTime = 0;
    unsavedFocusTime = 0;
    const task = allTasks.find(t => t.name === currentFocusedTaskName);
    if (task) {
        updateFocusTaskDisplayTime(task);
    } else {
        const elapsedEl = document.getElementById("fTaskTimeElapsed");
        if (elapsedEl) elapsedEl.innerText = "⏱️ Session: 00:00 (Total: 0s)";
    }
    updateTimerDisplay();
}

function completeFocusedTask() {
    const select = document.getElementById("focusTaskSelect");
    if (!select) return;
    const selectedName = select.value;
    if (!selectedName) return;

    const finalUnsaved = unsavedFocusTime;
    unsavedFocusTime = 0;

    const task = allTasks.find(t => t.name === selectedName);
    let totalTaskTime = taskElapsedTime;
    if (task) {
        task.focusTime = (task.focusTime || 0) + finalUnsaved;
        totalTaskTime = task.focusTime;
    }

    const updatePromise = finalUnsaved > 0 ? 
        fetchWithAuth("/updateFocusTime", {
            method: "POST",
            body: `{"name":"${selectedName.replace(/'/g, "\\'")}","focusTime":${finalUnsaved}}`
        }) : Promise.resolve();

    updatePromise.then(() => {
        fetchWithAuth("/markDone", {
            method: "POST",
            body: selectedName
        }).then(() => {
            focusTasksCompleted++;
            const countEl = document.getElementById("statCompletedCount");
            if (countEl) countEl.innerText = focusTasksCompleted;
            
            let mins = Math.floor(totalTaskTime / 60);
            let secs = totalTaskTime % 60;
            let durationStr = mins > 0 ? `${mins}m ${secs}s` : `${secs}s`;
            let now = new Date();
            let stampStr = now.toLocaleDateString([], {month: 'short', day: 'numeric'}) + ", " + now.toLocaleTimeString([], {hour: '2-digit', minute:'2-digit'});
            
            focusHistory.unshift({ name: selectedName, duration: durationStr, stamp: stampStr });
            updateFocusHistoryUI();

            playAlertSound('complete');
            triggerCelebration();

            taskElapsedTime = 0;
            unsavedFocusTime = 0;
            currentFocusedTaskName = "";
            resetTimer();

            loadTasks().then(() => {
                initFocusMode();
            });
        });
    });
}

function updateFocusHistoryUI() {
    const logContainer = document.getElementById("focusHistoryLog");
    if (!logContainer) return;
    if (focusHistory.length === 0) {
        logContainer.innerHTML = `<div class="empty-history-text">No completed sessions yet.</div>`;
        return;
    }
    logContainer.innerHTML = "";
    focusHistory.forEach(item => {
        const div = document.createElement("div");
        div.className = "modal-task-item";
        div.style.background = "rgba(255,255,255,0.02)";
        div.innerHTML = `
            <div style="display: flex; flex-direction: column; gap: 4px; text-align: left;">
                <span style="font-weight: 600; color: #fff;">${item.name}</span>
                <span style="font-size: 11px; color: var(--text-muted);">${item.stamp}</span>
            </div>
            <span class="badge stat-done" style="white-space: nowrap;">⏱️ ${item.duration}</span>
        `;
        logContainer.appendChild(div);
    });
}

function triggerCelebration() {
    const overlay = document.createElement("div");
    overlay.className = "celebration-overlay";
    overlay.innerHTML = `
        <div class="celebration-content">
            <span class="celebration-emoji">🎉</span>
            <h2>Session Completed!</h2>
            <p>Task marked done successfully. Keep it up!</p>
        </div>
    `;
    document.body.appendChild(overlay);
    setTimeout(() => {
        overlay.classList.add("fade-out");
        setTimeout(() => overlay.remove(), 500);
    }, 2200);
}

// ==========================================
// CALENDAR VIEW MODULE
// ==========================================
function renderCalendar() {
    const grid = document.getElementById("calendarGrid");
    const display = document.getElementById("calendarMonthYearDisplay");
    if (!grid || !display) return;

    grid.innerHTML = "";

    const monthNames = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];
    display.innerText = `${monthNames[currentMonth]} ${currentYear}`;

    // Get first day of the month
    const firstDay = new Date(currentYear, currentMonth, 1).getDay();
    // Get total days in month
    const totalDays = new Date(currentYear, currentMonth + 1, 0).getDate();
    // Get total days of previous month
    const prevMonthDays = new Date(currentYear, currentMonth, 0).getDate();

    const today = new Date();

    // 1. Render previous month cells (prefix padding)
    for (let i = firstDay - 1; i >= 0; i--) {
        const day = prevMonthDays - i;
        const prevMonthVal = currentMonth === 0 ? 11 : currentMonth - 1;
        const prevYearVal = currentMonth === 0 ? currentYear - 1 : currentYear;
        const cell = createCalendarCell(day, prevMonthVal, prevYearVal, true);
        grid.appendChild(cell);
    }

    // 2. Render current month cells
    for (let day = 1; day <= totalDays; day++) {
        const isToday = (today.getDate() === day && today.getMonth() === currentMonth && today.getFullYear() === currentYear);
        const cell = createCalendarCell(day, currentMonth, currentYear, false, isToday);
        grid.appendChild(cell);
    }

    // 3. Render next month cells (suffix padding to complete 42 cell grid)
    const totalRendered = firstDay + totalDays;
    const paddingNeeded = 42 - totalRendered;
    for (let day = 1; day <= paddingNeeded; day++) {
        const nextMonthVal = currentMonth === 11 ? 0 : currentMonth + 1;
        const nextYearVal = currentMonth === 11 ? currentYear + 1 : currentYear;
        const cell = createCalendarCell(day, nextMonthVal, nextYearVal, true);
        grid.appendChild(cell);
    }
}

function createCalendarCell(day, m, y, isOtherMonth, isToday = false) {
    const cell = document.createElement("div");
    cell.className = "calendar-day-cell";
    if (isOtherMonth) cell.classList.add("other-month");
    if (isToday) cell.classList.add("today");

    // Format ISO date string
    const dateStr = `${y}-${(m + 1).toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}`;

    // Look up tasks matching this date
    const tasksOnDay = allTasks.filter(t => t.deadline === dateStr);

    cell.innerHTML = `<span class="calendar-day-number">${day}</span>`;

    if (tasksOnDay.length > 0 || calendarNotes[dateStr]) {
        const dotContainer = document.createElement("div");
        dotContainer.className = "calendar-indicators-container";
        
        // Add dot indicators
        tasksOnDay.forEach(task => {
            const dot = document.createElement("span");
            dot.className = "calendar-dot";
            if (task.status === "Done") {
                dot.classList.add("dot-done");
            } else {
                dot.classList.add(`dot-pri-${task.priority}`);
            }
            dotContainer.appendChild(dot);
        });

        if (calendarNotes[dateStr]) {
            const noteIndicator = document.createElement("span");
            noteIndicator.innerText = "📝";
            noteIndicator.style.fontSize = "12px";
            noteIndicator.style.cursor = "pointer";
            noteIndicator.title = "Notes: " + calendarNotes[dateStr];
            dotContainer.appendChild(noteIndicator);
        }
        
        cell.appendChild(dotContainer);

        // Hover tooltip
        let tooltipText = "";
        if (tasksOnDay.length > 0) {
            tooltipText += tasksOnDay.map(t => `${t.status === 'Done' ? '✓' : '•'} ${t.name}`).join("\n");
        }
        if (calendarNotes[dateStr]) {
            if (tooltipText) tooltipText += "\n\n";
            tooltipText += "Notes:\n" + calendarNotes[dateStr];
        }
        cell.title = tooltipText;
    }

    // Click handler to open details modal
    cell.onclick = () => openCalendarModal(dateStr, tasksOnDay);

    return cell;
}

function navigateCalendar(dir) {
    currentMonth += dir;
    if (currentMonth < 0) {
        currentMonth = 11;
        currentYear--;
    } else if (currentMonth > 11) {
        currentMonth = 0;
        currentYear++;
    }
    renderCalendar();
}

function openCalendarModal(dateString, tasks) {
    const modal = document.getElementById("calendarCellModal");
    const title = document.getElementById("modalDateTitle");
    const body = document.getElementById("modalTaskList");
    if (!modal || !title || !body) return;

    activeModalDate = dateString;

    // Format display title
    const d = new Date(dateString + "T00:00:00");
    const formatTitle = d.toLocaleDateString([], { weekday: 'long', month: 'short', day: 'numeric', year: 'numeric' });
    title.innerText = formatTitle;

    body.innerHTML = "";

    if (!tasks || tasks.length === 0) {
        body.innerHTML = `<div style="text-align:center; color:var(--text-muted); font-size:13.5px; padding:15px 0;">No deadlines scheduled on this day.</div>`;
    } else {
        tasks.forEach(task => {
            let priLabel = task.priority === 1 ? "High" : (task.priority === 2 ? "Medium" : "Low");
            let priClass = task.priority === 1 ? "pri-high" : (task.priority === 2 ? "pri-medium" : "pri-low");
            let statClass = task.status === "Done" ? "stat-done" : (task.status === "Overdue" ? "stat-overdue" : "stat-pending");

            const div = document.createElement("div");
            div.className = "modal-task-item";
            div.innerHTML = `
                <div class="modal-task-left">
                    <span class="modal-tname">${task.name}</span>
                    <span class="modal-tcat">${task.category || 'General'}</span>
                </div>
                <div style="display:flex; gap:6px;">
                    <span class="badge ${priClass}">${priLabel}</span>
                    <span class="badge ${statClass}">${task.status}</span>
                </div>
            `;
            body.appendChild(div);
        });
    }

    // Load note
    const noteInput = document.getElementById("modalDayNoteInput");
    if (noteInput) {
        noteInput.value = calendarNotes[dateString] || "";
    }

    modal.classList.add("active");
}

function saveDayNote() {
    if (!activeModalDate) return;
    const noteInput = document.getElementById("modalDayNoteInput");
    const noteText = noteInput ? noteInput.value.trim() : "";

    const payload = JSON.stringify({ date: activeModalDate, note: noteText });

    fetchWithAuth("/saveNote", {
        method: "POST",
        body: payload
    }).then(() => {
        if (noteText) {
            calendarNotes[activeModalDate] = noteText;
        } else {
            delete calendarNotes[activeModalDate];
        }
        renderCalendar();
        closeCalendarModal(null);
        alert("Note saved successfully!");
    }).catch(e => {
        console.error("Error saving note:", e);
        alert("Failed to save note. Check server connection.");
    });
}

function closeCalendarModal(event) {
    const modal = document.getElementById("calendarCellModal");
    if (modal) {
        modal.classList.remove("active");
    }
}

// ==========================================
// EXPORTS REPORT DOWNLOAD UTILITIES
// ==========================================
function triggerDownload(endpoint, filename) {
    // Generate secure URL with authorization token query param
    const url = `${endpoint}?token=${token}`;
    
    const a = document.createElement("a");
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
}

function openPrintSummary() {
    const url = `/exportSummary?token=${token}`;
    window.open(url, '_blank');
}

// ==========================================
// ANALYTICS & INSIGHTS ENGINE
// ==========================================
let statusChartInstance = null;
let priorityChartInstance = null;
let categoryChartInstance = null;

function loadAnalyticsAndCharts() {
    fetchWithAuth("/getAnalytics")
        .then(res => res.json())
        .then(data => {
            renderInsightsList(data.insights);
            renderAnalyticsCharts(data);
        })
        .catch(e => console.error("Error loading analytics:", e));
}

function renderInsightsList(insights) {
    const list = document.getElementById("insightsList");
    if (!list) return;
    list.innerHTML = "";
    if (!insights || insights.length === 0) {
        list.innerHTML = `<li>No insights generated yet. Focus on tasks to begin tracking!</li>`;
        return;
    }
    insights.forEach(ins => {
        const li = document.createElement("li");
        li.innerText = ins;
        list.appendChild(li);
    });
}

function renderAnalyticsCharts(analyticsData) {
    if (statusChartInstance) statusChartInstance.destroy();
    if (priorityChartInstance) priorityChartInstance.destroy();
    if (categoryChartInstance) categoryChartInstance.destroy();

    const textLight = 'rgba(255, 255, 255, 0.7)';
    const gridColor = 'rgba(255, 255, 255, 0.08)';

    // 1. Calculate Status
    let done = 0, pending = 0, overdue = 0;
    let high = 0, medium = 0, low = 0;

    allTasks.forEach(task => {
        if (task.status === "Done") done++;
        else if (task.status === "Overdue") overdue++;
        else pending++;

        if (task.priority === 1) high++;
        else if (task.priority === 2) medium++;
        else if (task.priority === 3) low++;
    });

    const ctxStatus = document.getElementById('statusChart').getContext('2d');
    statusChartInstance = new Chart(ctxStatus, {
        type: 'doughnut',
        plugins: [{
            id: 'centerText',
            beforeDraw: function(chart) {
                const width = chart.width;
                const height = chart.height;
                const ctx = chart.ctx;
                ctx.restore();
                
                let doneVal = chart.data.datasets[0].data[0] || 0;
                let pendingVal = chart.data.datasets[0].data[1] || 0;
                let overdueVal = chart.data.datasets[0].data[2] || 0;
                let totalVal = doneVal + pendingVal + overdueVal;
                let percentageVal = totalVal > 0 ? Math.round((doneVal / totalVal) * 100) : 0;
                
                const fontSize = (height / 180).toFixed(2);
                ctx.font = "600 " + fontSize + "em Outfit";
                ctx.textBaseline = "middle";
                ctx.fillStyle = "#ffffff";
                
                const text = percentageVal + "%";
                const textX = Math.round((width - ctx.measureText(text).width) / 2);
                
                const chartArea = chart.chartArea;
                const centerY = chartArea ? (chartArea.top + chartArea.bottom) / 2 : height / 2;
                
                ctx.fillText(text, textX, centerY - 10);
                
                ctx.font = "500 " + (fontSize * 0.35).toFixed(2) + "em Outfit";
                ctx.fillStyle = "rgba(255, 255, 255, 0.5)";
                const subText = "Complete";
                const subTextX = Math.round((width - ctx.measureText(subText).width) / 2);
                ctx.fillText(subText, subTextX, centerY + 18);
                ctx.save();
            }
        }],
        data: {
            labels: ['Done', 'Pending', 'Overdue'],
            datasets: [{
                data: [done, pending, overdue],
                backgroundColor: [
                    'rgba(6, 214, 160, 0.7)',
                    'rgba(79, 172, 254, 0.7)',
                    'rgba(255, 107, 107, 0.7)'
                ],
                borderColor: [
                    '#06d6a0',
                    '#4facfe',
                    '#ff6b6b'
                ],
                borderWidth: 1
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            cutout: '72%',
            plugins: {
                legend: {
                    position: 'bottom',
                    labels: { color: textLight, font: { family: 'Outfit' } }
                }
            }
        }
    });

    // 2. Priority Chart
    const ctxPriority = document.getElementById('priorityChart').getContext('2d');
    priorityChartInstance = new Chart(ctxPriority, {
        type: 'bar',
        data: {
            labels: ['High', 'Medium', 'Low'],
            datasets: [{
                label: 'Tasks Count',
                data: [high, medium, low],
                backgroundColor: [
                    'rgba(255, 107, 107, 0.6)',
                    'rgba(255, 209, 102, 0.6)',
                    'rgba(6, 214, 160, 0.6)'
                ],
                borderColor: [
                    '#ff6b6b',
                    '#ffd166',
                    '#06d6a0'
                ],
                borderWidth: 1
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } },
            scales: {
                x: {
                    ticks: { color: textLight, font: { family: 'Outfit' } },
                    grid: { color: gridColor }
                },
                y: {
                    ticks: { color: textLight, font: { family: 'Outfit' }, stepSize: 1, precision: 0 },
                    grid: { color: gridColor }
                }
            }
        }
    });

    // 3. Category Distribution Chart
    const catData = analyticsData.categoryDistribution || {};
    let catLabels = Object.keys(catData);
    let catValues = Object.values(catData);
    
    if (catLabels.length === 0) {
        catLabels = ["None"];
        catValues = [0];
    }

    const ctxCategory = document.getElementById('categoryChart').getContext('2d');
    categoryChartInstance = new Chart(ctxCategory, {
        type: 'bar',
        data: {
            labels: catLabels,
            datasets: [{
                label: 'Tasks Count',
                data: catValues,
                backgroundColor: 'rgba(79, 172, 254, 0.6)',
                borderColor: '#4facfe',
                borderWidth: 1
            }]
        },
        options: {
            indexAxis: 'y',
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } },
            scales: {
                x: {
                    ticks: { color: textLight, font: { family: 'Outfit' }, stepSize: 1, precision: 0 },
                    grid: { color: gridColor }
                },
                y: {
                    ticks: { color: textLight, font: { family: 'Outfit' } },
                    grid: { color: gridColor }
                }
            }
        }
    });
}
