;(function () {
  'use strict'

  var container = document.querySelector('.toc-related-seealso')
  if (!container) return

  var article = document.querySelector('article.doc')
  if (!article) return

  var currentPath = window.location.pathname
  var seen = {}
  var internal = []
  var external = []

  // Collect prev/next hrefs to exclude them from see-also
  var navLinks = document.querySelectorAll('.toc-related-nav a')
  for (var n = 0; n < navLinks.length; n++) {
    seen[navLinks[n].href] = true
  }

  var links = article.querySelectorAll('a[href]')
  for (var i = 0; i < links.length; i++) {
    var a = links[i]
    var href = a.href
    var text = a.textContent.trim()

    // Skip anchors, empty text, bare URLs that are too long, and self-links
    if (!text || a.classList.contains('anchor') || href.indexOf('#') === href.length - 1) continue
    if (a.pathname === currentPath) continue
    if (seen[href]) continue
    seen[href] = true

    if (a.classList.contains('xref') && a.classList.contains('page')) {
      internal.push({ href: a.getAttribute('href'), text: text })
    } else if (a.hostname && a.hostname !== window.location.hostname && a.target === '_blank') {
      // Only collect external links that open in new tab (editorial links, not bare code URLs)
      if (text.length > 50) continue
      external.push({ href: href, text: text })
    }
  }

  if (internal.length === 0 && external.length === 0) return

  var title = document.createElement('h3')
  title.textContent = 'See Also'
  container.appendChild(title)

  var list = document.createElement('ul')

  for (var j = 0; j < internal.length; j++) {
    var li = document.createElement('li')
    li.className = 'toc-related-internal'
    var link = document.createElement('a')
    link.href = internal[j].href
    link.textContent = internal[j].text
    li.appendChild(link)
    list.appendChild(li)
  }

  for (var k = 0; k < external.length; k++) {
    var eli = document.createElement('li')
    eli.className = 'toc-related-external'
    var elink = document.createElement('a')
    elink.href = external[k].href
    elink.target = '_blank'
    elink.rel = 'noopener'
    elink.textContent = external[k].text + ' '
    var icon = document.createElement('span')
    icon.className = 'toc-related-ext-icon'
    icon.textContent = '\u2197'
    elink.appendChild(icon)
    eli.appendChild(elink)
    list.appendChild(eli)
  }

  container.appendChild(list)

  // Show the parent .toc-related if it was hidden
  var related = container.closest('.toc-related')
  if (related) related.classList.add('has-content')
})()
