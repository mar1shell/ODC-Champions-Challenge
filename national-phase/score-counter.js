// this script extracts and sums up the points from test case elements on a webpage
// so we can have a quick overview of the total score achieved before submitting

function extractPoints(str) {
  const match = str.match(/points:(\d+)/);
  if (match && match[1]) {
    return parseInt(match[1], 10);
  }
  return null;
}

const x = [
  ...document.querySelectorAll(
    "#scrollable-pane > div > ide-page > div > div.cg-ide.theme-black > div.main > div.main-inner > div.ide-content.code-normal.console-normal > div > div.right-bloc.testcases-actions-container > div.testcases-bloc.bloc > div.bloc-inner > div > div > div.testcase.success"
  ),
];
x.map((e) => e.title);
x.map((e) => extractPoints(e.title)).reduce((a, c) => a + c, 0);
