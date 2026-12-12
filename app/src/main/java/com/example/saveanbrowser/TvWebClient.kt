package com.example.saveanbrowser

import android.annotation.SuppressLint
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream

open class TvWebClient(
    private val getBaseDomain: () -> String,
    private val urlUpdater: (String) -> Unit
) : WebViewClient() {

    private val adHosts = listOf(
        "doubleclick.net", "googleadservices.com", "taboola.com",
        "adservice.google", "popads.net", "exoclick.com", "juicyads.com",
    )

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val isAdBlockEnabled = true

        if (isAdBlockEnabled) {
            val requestUrl = request.url.toString()
            if (adHosts.any { requestUrl.contains(it) }) {
                return WebResourceResponse(
                    "text/plain",
                    "UTF-8",
                    ByteArrayInputStream("".toByteArray(Charsets.UTF_8))
                )
            }
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url.toString()
        if (!(url.startsWith("http://") || url.startsWith("https://"))) {
            view.post {
                android.widget.Toast.makeText(view.context, "External app links are blocked on TV.", android.widget.Toast.LENGTH_SHORT).show()
            }
            return true
        }
        return false
    }

    @Deprecated("Deprecated in Java")
    override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
        if (!(url.startsWith("http://") || url.startsWith("https://"))) {
            view.post {
                android.widget.Toast.makeText(view.context, "External app links are blocked on TV.", android.widget.Toast.LENGTH_SHORT).show()
            }
            return true
        }
        return false
    }

    @SuppressLint("WebViewClientOnReceivedSslError")
    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
        handler?.cancel()
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        urlUpdater(url)

        val embeddedEngineJs = """
            (function() {
                if (window._saveanEngineInjected) return;
                window._saveanEngineInjected = true;

                function enforceDesktop() {
                    var meta = document.querySelector('meta[name="viewport"]');
                    if (!meta) {
                        meta = document.createElement('meta');
                        meta.name = 'viewport';
                        meta.content = 'width=1440, initial-scale=1.0';
                        document.head.appendChild(meta);
                    } else if (meta.content !== 'width=1440, initial-scale=1.0') {
                        meta.content = 'width=1440, initial-scale=1.0';
                    }
                    
                    var nukeStyle = document.getElementById('tv-nuke-style');
                    if (!nukeStyle) {
                        nukeStyle = document.createElement('style');
                        nukeStyle.id = 'tv-nuke-style';
                        document.head.appendChild(nukeStyle);
                    }
                    nukeStyle.innerHTML = 'html, body { min-width: 1440px !important; overflow: auto !important; position: static !important; } div.ad-modal, div.popads-modal, div[id*="adblock" i], div[class*="detect" i], .vjs-title-bar, .vjs-title-bar-content, .vjs-title-bar-title, .vjs-title-bar-description, .vjs-custom-title, [class*="vjs-title" i], [id*="vjs-title" i], .vjs-title-bar-wrapper, .art-title, .art-header, .jw-title, [class*="art-title" i], [id*="art-title" i] { display: none !important; opacity: 0 !important; pointer-events: none !important; } .btn-danger, a.btn-danger, button.btn-danger { display: none !important; opacity: 0 !important; pointer-events: none !important; }';

                    window.fuckAdBlock = { on: function() { return this; }, onDetected: function() { return this; }, onNotDetected: function() { return this; } };
                    window.BlockAdBlock = window.fuckAdBlock;
                    window.isAdBlockActive = false;
                    window.adblock = false;
                }

                enforceDesktop();
                setInterval(enforceDesktop, 1000);

                var cachedVideo = null;
                function getVideo() {
                    if (cachedVideo && cachedVideo.parentNode) return cachedVideo;
                    var v = document.querySelector('video');
                    if (!v) {
                        var iframes = document.querySelectorAll('iframe');
                        for (var i = 0; i < iframes.length; i++) {
                            try {
                                var doc = iframes[i].contentDocument || iframes[i].contentWindow.document;
                                if (doc) {
                                    var iv = doc.querySelector('video');
                                    if (iv) { v = iv; break; }
                                }
                            } catch(e) {}
                        }
                    }
                    cachedVideo = v;
                    return v;
                }

                var style = document.getElementById('tv-focus-style');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'tv-focus-style';
                    style.innerHTML = '*:focus { outline: 8px solid #009CFF !important; outline-offset: 4px !important; box-shadow: 0 0 30px #009CFF !important; scroll-margin-top: 150px !important; }';
                    document.head.appendChild(style);
                }

                document.addEventListener('focusin', function(e) {
                    if (e.target.scrollIntoView) {
                        e.target.scrollIntoView({ behavior: 'smooth', block: 'center' });
                    }
                }, true);

                document.addEventListener('keydown', function(e) {
                    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                        var amount = e.key === 'ArrowDown' ? 70 : -70;
                        var menus = document.querySelectorAll('.seasons, .episodes, .dropdown-menu, .vjs-menu-content');
                        for(var i=0; i<menus.length; i++) {
                            var m = menus[i];
                            var computedStyle = window.getComputedStyle(m);
                            if (computedStyle.display !== 'none' && computedStyle.visibility !== 'hidden' && computedStyle.opacity !== '0' && m.scrollHeight > m.clientHeight) {
                                m.scrollBy({top: amount, behavior: 'smooth'});
                                e.preventDefault();
                                return;
                            }
                        }
                    }
                }, true);

                document.addEventListener('click', function(e) {
                    var link = e.target.closest('a');
                    if (link && link.getAttribute('target') === '_blank') {
                        e.preventDefault();
                        window.location.href = link.href;
                    }
                }, true);

                setTimeout(function() {
                    if (window.AndroidBridge) {
                        var credsStr = window.AndroidBridge.getCredentials();
                        if (credsStr !== "null") {
                            try {
                                var creds = JSON.parse(credsStr);
                                var userField = document.querySelector('input[type="text"], input[type="email"], input[name*="user"]');
                                var passField = document.querySelector('input[type="password"]');
                                if (userField && passField) {
                                    userField.value = creds.user;
                                    passField.value = creds.pass;
                                }
                            } catch(e) {}
                        }

                        document.querySelectorAll('form').forEach(function(form) {
                            form.addEventListener('submit', function() {
                                var u = form.querySelector('input[type="text"], input[type="email"], input[name*="user"]');
                                var p = form.querySelector('input[type="password"]');
                                if (u && p && u.value && p.value) {
                                    window.AndroidBridge.saveCredentials(u.value, p.value);
                                }
                            });
                        });
                    }
                }, 1500);

                var _last_resumed_url = "";
                function applyResume(time) {
                    var currentUrl = window.location.href;
                    if (_last_resumed_url === currentUrl || time <= 5) return;
                    var checkCount = 0;
                    var seekInterval = setInterval(function() {
                        var v = getVideo();
                        checkCount++;
                        if (v && v.duration > 0 && v.readyState >= 3) {
                            clearInterval(seekInterval);
                            if (_last_resumed_url !== currentUrl) {
                                v.currentTime = time;
                                _last_resumed_url = currentUrl;
                            }
                        }
                        if (checkCount > 30) clearInterval(seekInterval);
                    }, 500);
                }

                function runInitialResume() {
                    var currentUrl = window.location.href;
                    if (_last_resumed_url === currentUrl) return;
                    var savedTime = window.WatchTrackerBridge ? window.WatchTrackerBridge.getSavedTime(currentUrl) : 0;
                    if (savedTime > 5) applyResume(savedTime);
                }

                // REDESIGN: the new site asks "Continue watching? Resume from 19:05 or start from the beginning"
                // with "Start over" and "Continue" buttons. Find that box's Continue button and press it.
                function saveanVisible(el) {
                    if (!el || el.disabled || el.isConnected === false) return false;
                    if (!el.getClientRects || el.getClientRects().length === 0) return false;
                    var cs = window.getComputedStyle(el);
                    return cs.visibility !== 'hidden' && cs.display !== 'none' && cs.opacity !== '0';
                }
                function findSiteResumeButton() {
                    var p = window.location.pathname;
                    if (p.indexOf('/play/') === -1 && p.indexOf('/view/') === -1) return null;
                    var btns = document.querySelectorAll('button, [role="button"]');
                    for (var i = 0; i < btns.length; i++) {
                        var b = btns[i];
                        var t = (b.textContent || '').replace(/\s+/g, ' ').toLowerCase().trim();
                        if (t !== 'continue' && t !== 'resume' && t.indexOf('continue watching') !== 0) continue;
                        if (!saveanVisible(b)) continue;
                        // Make sure it is the resume box: an ancestor mentions continue watching / resume from / start over
                        var box = b.parentElement;
                        for (var up = 0; box && up < 8; up++, box = box.parentElement) {
                            var bt = (box.innerText || box.textContent || '').toLowerCase();
                            if (bt.indexOf('continue watching') !== -1 || bt.indexOf('resume from') !== -1 || bt.indexOf('start over') !== -1) return b;
                        }
                    }
                    return null;
                }
                function pressSiteResume(b) {
                    var now = Date.now();
                    if (b._saveanPressedAt && now - b._saveanPressedAt < 1500) return;
                    b._saveanPressedAt = now;
                    try { b.focus(); } catch(e) {}
                    try { b.click(); } catch(e) {}
                    // The box also accepts Enter. If it is still showing shortly after, press Enter on it as a backup.
                    setTimeout(function() {
                        if (!saveanVisible(b)) return;
                        try { b.click(); } catch(e) {}
                        ['keydown', 'keyup'].forEach(function(type) {
                            var ev = new KeyboardEvent(type, { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true });
                            try { b.dispatchEvent(ev); } catch(e) {}
                            try { document.dispatchEvent(new KeyboardEvent(type, { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true })); } catch(e) {}
                        });
                    }, 900);
                }

                function checkAndClickContinue() {
                    var siteResume = findSiteResumeButton();
                    if (siteResume) { pressSiteResume(siteResume); return true; }

                    var mainVid = getVideo();
                    if (mainVid && mainVid.duration > 180 && !mainVid.paused && mainVid.currentTime > 5) return false;
                    var btn = document.getElementById('progress-continue-button');
                    if (!btn) {
                        var iframes = document.querySelectorAll('iframe');
                        for (var i = 0; i < iframes.length; i++) {
                            try {
                                var doc = iframes[i].contentDocument || iframes[i].contentWindow.document;
                                if (doc) {
                                    var iframeBtn = doc.getElementById('progress-continue-button');
                                    if (iframeBtn) { btn = iframeBtn; break; }
                                }
                            } catch(e) {}
                        }
                    }
                    if (btn && btn.offsetParent !== null) {
                        var text = (btn.innerText || btn.textContent || '').toLowerCase().trim();
                        var cls = (btn.className || '').toLowerCase();
                        
                        var isPlayButton = cls.includes('vjs-big-play-button') || cls.includes('plyr__control--overlaid');
                        var hasStarted = mainVid && mainVid.currentTime > 5;
                        
                        if (text.includes('continue watching') || text === 'continue' || text.includes('resume') || (isPlayButton && !hasStarted)) {
                            var savedTime = window.WatchTrackerBridge ? window.WatchTrackerBridge.getSavedTime(window.location.href) : 0;
                            ['mousedown', 'mouseup', 'click'].forEach(function(evType) {
                                var ev = new MouseEvent(evType, { bubbles: true, cancelable: true, view: window });
                                btn.dispatchEvent(ev);
                            });
                            btn.click();
                            if (savedTime > 0) applyResume(savedTime);
                            return true;
                        }
                    }
                    var elements = document.querySelectorAll('.vjs-big-play-button, .plyr__control--overlaid, .art-state, .jw-display-icon-container, button, [role="button"]');
                    for (var j = 0; j < elements.length; j++) {
                        var el = elements[j];
                        if (el.offsetParent !== null) {
                            var text2 = (el.innerText || el.textContent || '').toLowerCase().trim();
                            var cls2 = (el.className || '').toLowerCase();
                            var isPlayButton2 = cls2.includes('vjs-big-play-button') || cls2.includes('plyr__control--overlaid');
                            var hasStarted2 = mainVid && mainVid.currentTime > 5;

                            if (text2.includes('continue watching') || text2 === 'continue' || text2 === 'resume' || text2.includes('resume watching') || (isPlayButton2 && !hasStarted2)) {
                                el.click();
                                return true;
                            }
                        }
                    }
                    return false;
                }

                function runExtraction(forceHudTrigger) {
                    if (checkAndClickContinue() && forceHudTrigger !== true) return; 

                    var href = window.location.href;
                    var isWatchPage = (href.includes('/view/') || href.includes('/watch/') || href.includes('/play/') || href.includes('/episode/')) && !href.includes('/watch-history'); // new site plays at /shows/play/ and /movies/play/
                    if (!isWatchPage) return;

                    var baseTitle = "";
                    var cleanTitle = "";
                    var seasonEpisodeStr = "";

                    if (window.show_storage && window.show_storage.title) {
                        baseTitle = window.show_storage.title;
                        cleanTitle = baseTitle;
                        var year = window.show_storage.year || "";
                        if (year && !baseTitle.includes(year)) baseTitle += " (" + year + ")";
                    }

                    // REDESIGN: the new site never changes document.title, so read the heading above the
                    // player instead, e.g. "The Flash (2014) - Season 1, Episode 12" or "Bad Day (2026)".
                    if (!baseTitle) {
                        var headEl = document.querySelector('.movie-detail h2, .movie-detail h1, .jw-title-primary');
                        var headTxt = headEl ? (headEl.innerText || headEl.textContent || '').replace(/\s+/g, ' ').trim() : '';
                        var hm = headTxt.match(/^(.+?)\s*\((\d{4})\)/);
                        if (hm) {
                            cleanTitle = hm[1].trim();
                            baseTitle = cleanTitle + " (" + hm[2] + ")";
                        } else if (headTxt) {
                            cleanTitle = headTxt.replace(/\s*-\s*Season\s*\d+.*$/i, '').trim();
                            baseTitle = cleanTitle;
                        }
                    }

                    if (!baseTitle) {
                        var rawTitle = document.title || '';
                        if (/^Watch Latest Movies/i.test(rawTitle)) return; // generic site title: the heading has not rendered yet
                        var baseDomain = '${getBaseDomain().replace("https://www.", "").replace("https://", "")}';
                        var domainRegex = new RegExp('(-|\\\\|)?\\\\s*' + baseDomain.split('.')[0] + '.*', 'i');
                        cleanTitle = rawTitle.replace(domainRegex, '').replace(/^Watch\s+/i, '').replace(/\s*-\s*Free\s+(Movies|TV\s*Shows|Shows|Series).*$/i, '').replace(/\s*-\s*Look\s*Movie.*$/i, '').replace(/\s*Online Free.*$/i, '').replace(/^(show|movie)\s+/i, '').replace(/\s+on$/i, '').replace(/\s+online\s*$/i, '').trim();
                        while (cleanTitle.toLowerCase().startsWith('show ') || cleanTitle.toLowerCase().startsWith('movie ') || cleanTitle.toLowerCase().endsWith(' on')) {
                             cleanTitle = cleanTitle.replace(/^(show|movie)\s+/i, '').replace(/\s+on$/i, '').trim();
                        }
                        baseTitle = cleanTitle.replace(/\s*(Season|S)\s*\d+.*$/i, '').replace(/\s*-\s*$/, '').trim();
                        baseTitle = baseTitle.replace(/(.+?)\s*(\d{4})$/, function(match, p1, p2) { return p1.trim() + " (" + p2 + ")"; }).trim();
                    }
                    
                    if (baseTitle === "Watch History" || baseTitle === "History" || baseTitle === "Just a moment...") return;
                    if (!cleanTitle) cleanTitle = baseTitle;

                    var hash = window.location.hash;
                    var sMatch = hash.match(/#S(\d+)/i) || href.match(/[?&]season=(\d+)/i) || href.match(/season[/=_-](\d+)/i) || href.match(/[/?&-]s(\d{1,2})[-_]?e\d{1,3}\b/i) || href.match(/[?&]s=(\d+)/i);
                    var eMatch = hash.match(/-E(\d+)/i) || href.match(/[?&]episode=(\d+)/i) || href.match(/episode[/=_-](\d+)/i) || href.match(/[/?&-]s\d{1,2}[-_]?e(\d{1,3})\b/i) || href.match(/[?&]e=(\d+)/i);
                    if (sMatch && eMatch) { 
                        seasonEpisodeStr = "S" + sMatch[1] + " E" + eMatch[1]; 
                        if (window.seasons) {
                            try {
                                var sObj = typeof window.seasons === 'string' ? JSON.parse(window.seasons) : window.seasons;
                                var sData = sObj[sMatch[1]];
                                if (sData && sData.episodes) {
                                    var eData = sData.episodes[eMatch[1]];
                                    if (eData && eData.title) {
                                        seasonEpisodeStr += " - " + eData.title;
                                    }
                                }
                            } catch(e) {}
                        }
                    } 
                    else if (sMatch) { seasonEpisodeStr = "S" + sMatch[1]; }

                    var posterUrl = window._cached_poster_url || "";
                    if (!posterUrl) {
                        if (window.show_storage) posterUrl = window.show_storage.backdrop_medium || window.show_storage.backdrop_huge || window.show_storage.poster_medium || "";
                        if (!posterUrl) {
                            // REDESIGN: og:image is now the same YouTube picture on every page, so prefer the player's own poster
                            var pv = getVideo();
                            if (pv && pv.poster) posterUrl = pv.poster;
                        }
                        if (!posterUrl) {
                            var jwPrev = document.querySelector('.jw-preview');
                            var bgImg = jwPrev ? (jwPrev.style.backgroundImage || '') : '';
                            var bgM = bgImg.match(/url\(["']?(.*?)["']?\)/);
                            if (bgM && bgM[1]) posterUrl = bgM[1];
                        }
                        if (!posterUrl) {
                            var meta = document.querySelector('meta[property="og:image"], meta[name="twitter:image"], meta[property="og:image:alt"]');
                            if (meta && meta.content && meta.content.indexOf('ytimg.com') === -1) posterUrl = meta.content;
                        }
                        if (posterUrl) {
                            if (posterUrl.indexOf('//') === 0) { posterUrl = window.location.protocol + posterUrl; } 
                            else if (posterUrl.indexOf('/') === 0) { posterUrl = window.location.protocol + "//" + window.location.host + posterUrl; }
                            window._cached_poster_url = posterUrl;
                        }
                    }

                    var v = getVideo();
                    var currentTime = 0;
                    var duration = 0;
                    var isRealVideo = v && !isNaN(v.duration) && v.duration > 0;

                    if (isRealVideo || forceHudTrigger) {
                        currentTime = isRealVideo ? Math.floor(v.currentTime) : 0;
                        var isFiniteDuration = isRealVideo && !isNaN(v.duration) && isFinite(v.duration);
                        duration = isFiniteDuration ? Math.floor(v.duration) : 0;
                        
                        if (isRealVideo) window._last_real_time = currentTime; 
                        if (isRealVideo && !_last_resumed_url) runInitialResume();

                        if (forceHudTrigger === true || currentTime > 0) {
                            var currentTrackId = window.location.href;
                            if (!baseTitle) {
                                var baseDomain = '${getBaseDomain().replace("https://www.", "").replace("https://", "")}';
                                var domainRegex = new RegExp('(-|\\\\|)?\\\\s*' + baseDomain.split('.')[0] + '.*', 'i');
                                baseTitle = document.title.replace(domainRegex, '').trim();
                            }
                            
                            if ((forceHudTrigger === true || window._last_hud_track !== currentTrackId) && baseTitle && baseTitle !== "Just a moment...") {
                                // Only trigger title if the video is actually fullscreened in our engine
                                if (window.FullscreenBridge && document.getElementById('savean-fullscreen-hide')) {
                                    window._last_hud_track = currentTrackId;
                                    var targetDoc = v ? v.ownerDocument : document;
                                    var targetContainer = v ? (v.closest('.video-js, .vjs-lookmovie, .plyr, .jwplayer, .artplayer-app, .art-video-player, #player-container, [class*="player" i]') || v.parentNode) : document.body;
                                    if (targetContainer !== targetDoc.body && targetDoc.defaultView.getComputedStyle(targetContainer).position === 'static') {
                                        targetContainer.style.position = 'relative';
                                    }
                                    var displayText = baseTitle + (seasonEpisodeStr ? ' • ' + seasonEpisodeStr : '');
                                    window.FullscreenBridge.updateTitle(displayText);
                                }
                            }
                        }
                    } else {
                        var savedBaseTime = window.WatchTrackerBridge ? window.WatchTrackerBridge.getSavedTime(href) : 0;
                        var base = Math.max(savedBaseTime, window._last_real_time || 0);
                        if (!window._savean_watch_start) window._savean_watch_start = Date.now();
                        var elapsed = Math.floor((Date.now() - window._savean_watch_start) / 1000);
                        currentTime = base + elapsed;
                        duration = 5400; 
                    }

                    if (currentTime > 2 && window.WatchTrackerBridge) {
                        window.WatchTrackerBridge.saveProgress(href, cleanTitle, baseTitle, seasonEpisodeStr, currentTime, duration, posterUrl);
                    }
                }

                function checkAutoFullscreen(el) {
                    if (!el) return false;
                    var isDone = el.hasAttribute('auto-fs-done');
                    if (!isDone) {
                        el.setAttribute('auto-fs-done', 'true');
                        if (window.FullscreenBridge) {
                            window.FullscreenBridge.forceFullscreen();
                        }
                        return true;
                    }
                    return false;
                }

                document.addEventListener('playing', function(e) {
                    if (e.target && e.target.tagName === 'VIDEO') {
                        var justFullsized = checkAutoFullscreen(e.target);
                        if (window._is_skipping) return;
                        
                        // Wait for fullscreen transition to complete before showing title
                        var checkLimit = 20; // check for 2 seconds max
                        var checkFs = setInterval(function() {
                            if (document.fullscreenElement || document.webkitFullscreenElement || checkLimit <= 0) {
                                clearInterval(checkFs);
                                runExtraction(true);
                                runInitialResume();
                                if (window.FullscreenBridge) window.FullscreenBridge.onStateChanged(false);
                            }
                            checkLimit--;
                        }, 100);
                    }
                }, true);

                document.addEventListener('play', function(e) {
                    if (e.target && e.target.tagName === 'VIDEO') {
                        checkAutoFullscreen(e.target);
                        if (window._is_skipping) return;
                        // On normal play/resume, extraction will happen if not skipping
                        runExtraction(true);
                        if (window.FullscreenBridge) window.FullscreenBridge.onStateChanged(false);
                    }
                }, true);

                document.addEventListener('pause', function(e) {
                    if (e.target && e.target.tagName === 'VIDEO') {
                        if (window._is_skipping) return;
                        runExtraction(true);
                        if (window.FullscreenBridge) window.FullscreenBridge.onStateChanged(true);
                    }
                }, true);

                window.addEventListener('hashchange', function() {
                    var s = document.getElementById('savean-fullscreen-hide');
                    if (s) s.remove();
                    
                    if (window.FullscreenBridge && window.FullscreenBridge.exitFullscreen) {
                        window.FullscreenBridge.exitFullscreen();
                    }
                    
                    window._cached_poster_url = ""; 
                    window._last_hud_track = ""; 
                    _last_resumed_url = ""; 
                    window._savean_watch_start = Date.now(); 
                    runExtraction(false);
                });

                window.addEventListener('popstate', function() {
                    var s = document.getElementById('savean-fullscreen-hide');
                    if (s) s.remove();
                    window._last_hud_track = "";
                    if (window.FullscreenBridge && window.FullscreenBridge.exitFullscreen) {
                        window.FullscreenBridge.exitFullscreen();
                    }
                });

                setInterval(checkAndClickContinue, 2500);
                // REDESIGN: press Continue as soon as the box appears instead of waiting for the 2.5s timer
                try {
                    var _resumeCheckQueued = false;
                    new MutationObserver(function() {
                        if (_resumeCheckQueued) return;
                        _resumeCheckQueued = true;
                        setTimeout(function() {
                            _resumeCheckQueued = false;
                            var rb = findSiteResumeButton();
                            if (rb) pressSiteResume(rb);
                        }, 250);
                    }).observe(document.documentElement, { childList: true, subtree: true });
                } catch(e) {}
                var _last_tracked_url = window.location.href;
                
                function enforceClearHistoryAndLogin() {
                    var href = window.location.href;
                    if (href.includes('/watch-history')) {
                        var btns = document.querySelectorAll('button, a, .btn');
                        for (var i = 0; i < btns.length; i++) {
                            var el = btns[i];
                            var txt = (el.innerText || '').toLowerCase();
                            if ((txt.includes('clear') || txt.includes('delete')) && txt.includes('history')) {
                                el.style.setProperty('display', 'none', 'important');
                                el.style.setProperty('opacity', '0', 'important');
                                el.style.setProperty('pointer-events', 'none', 'important');
                            }
                        }
                    } else if (href === '${getBaseDomain()}/' || href === '${getBaseDomain()}') {
                        // We are on the exact root homepage. Find login/sign in links and click them
                        var loginLinks = document.querySelectorAll('a[href*="/account/login"], a[href*="/login"]');
                        for (var i = 0; i < loginLinks.length; i++) {
                            var el = loginLinks[i];
                            var txt = (el.innerText || '').toLowerCase();
                            if (txt.includes('login') || txt.includes('sign in')) {
                                el.click();
                                break;
                            }
                        }
                    }
                }
                
                // Run immediately for fast execution
                enforceClearHistoryAndLogin();
                // Then run frequently to catch elements as they load
                setInterval(enforceClearHistoryAndLogin, 500);
                
                setInterval(function() { 
                    if (window.location.href !== _last_tracked_url) {
                        _last_tracked_url = window.location.href;
                        window._last_hud_track = "";
                        // REDESIGN: episodes now change the address (?s=1&e=12) instead of the #hash, so reset per-episode state here too
                        window._cached_poster_url = "";
                        _last_resumed_url = "";
                        window._savean_watch_start = Date.now();
                        var s = document.getElementById('savean-fullscreen-hide');
                        if (s) s.remove();
                        if (window.FullscreenBridge && window.FullscreenBridge.exitFullscreen) {
                            window.FullscreenBridge.exitFullscreen();
                        }
                    }
                    var v = getVideo();
                    if (v && !v.paused) checkAutoFullscreen(v);
                    runExtraction(false); 
                }, 2500);
                runInitialResume();
            })();
        """.trimIndent()

        view.evaluateJavascript(embeddedEngineJs, null)
    }
}