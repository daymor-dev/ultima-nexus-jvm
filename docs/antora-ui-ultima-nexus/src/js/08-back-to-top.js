;(function () {
  'use strict'

  // Floating back-to-top button
  var btn = document.createElement('button')
  btn.className = 'back-to-top-floating'
  btn.setAttribute('aria-label', 'Back to top')
  btn.textContent = '\u2191'
  document.body.appendChild(btn)

  // TOC back-to-top container (div with percent + link)
  var tocBackToTop = document.querySelector('.toc-back-to-top')
  var tocLink = tocBackToTop ? tocBackToTop.querySelector('a') : null

  window.addEventListener('scroll', function () {
    var scrollTop = window.pageYOffset || document.documentElement.scrollTop
    var show = scrollTop > 400
    btn.style.display = show ? 'flex' : 'none'
    if (tocBackToTop) tocBackToTop.style.display = show ? 'flex' : 'none'
  })

  btn.addEventListener('click', function () {
    window.scrollTo({ top: 0, behavior: 'smooth' })
  })

  if (tocLink) {
    tocLink.addEventListener('click', function (e) {
      e.preventDefault()
      window.scrollTo({ top: 0, behavior: 'smooth' })
    })
  }
})()
