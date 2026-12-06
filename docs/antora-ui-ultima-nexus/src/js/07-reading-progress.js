;(function () {
  'use strict'

  var topBar = document.createElement('div')
  topBar.className = 'reading-progress-bar'
  document.body.appendChild(topBar)

  var tocFill = document.querySelector('.toc-progress-fill')
  var tocPercent = document.querySelector('.toc-progress-percent')

  window.addEventListener('scroll', update)
  window.addEventListener('load', update)

  function update () {
    var scrollTop = window.pageYOffset || document.documentElement.scrollTop
    var docHeight = document.documentElement.scrollHeight - window.innerHeight
    var pct = docHeight > 0 ? Math.min(scrollTop / docHeight * 100, 100) : 0

    topBar.style.width = pct + '%'

    if (tocFill) tocFill.style.height = pct + '%'
    if (tocPercent) tocPercent.textContent = Math.round(pct) + '%'
  }
})()
