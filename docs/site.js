// Copy buttons on code blocks.
document.querySelectorAll('.code .copy').forEach(function (b) {
  b.addEventListener('click', function () {
    var text = b.parentNode.querySelector('code').innerText;
    navigator.clipboard.writeText(text).then(function () {
      b.textContent = 'Copied';
      setTimeout(function () { b.textContent = 'Copy'; }, 1500);
    });
  });
});
