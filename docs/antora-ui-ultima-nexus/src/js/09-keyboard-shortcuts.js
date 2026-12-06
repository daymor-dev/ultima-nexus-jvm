;(function () {
  'use strict'
  document.addEventListener('keydown', function (e) {
    var target = e.target
    var isInput = target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.isContentEditable
    if (isInput) {
      if (e.key === 'Escape') target.blur()
      return
    }
    if (e.key === '/' || (e.key === 'k' && (e.ctrlKey || e.metaKey))) {
      e.preventDefault()
      var searchInput = document.getElementById('search-input')
      if (searchInput) searchInput.focus()
    }
  })
})()
