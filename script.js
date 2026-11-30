// Simple Flappy Bird clone
const canvas = document.getElementById('gameCanvas');
const ctx = canvas.getContext('2d');

const bird = {
  x: 80,
  y: canvas.height / 2,
  width: 34,
  height: 24,
  gravity: 0.6,
  lift: -10,
  velocity: 0,
  draw() {
    ctx.fillStyle = '#FF0';
    ctx.fillRect(this.x, this.y, this.width, this.height);
  },
  update() {
    this.velocity += this.gravity;
    this.y += this.velocity;
    if (this.y + this.height > canvas.height) {
      this.y = canvas.height - this.height;
      this.velocity = 0;
    }
    if (this.y < 0) {
      this.y = 0;
      this.velocity = 0;
    }
  },
  up() {
    this.velocity = this.lift;
  }
};

const pipes = [];
const pipeWidth = 50;
const gap = 120;
let frameCount = 0;
let score = 0;
let gameOver = false;

function createPipe() {
  const topHeight = Math.random() * (canvas.height - gap - 100) + 50;
  const bottomY = topHeight + gap;
  pipes.push({
    x: canvas.width,
    top: { y: 0, height: topHeight },
    bottom: { y: bottomY, height: canvas.height - bottomY },
    passed: false,
  });
}

function drawPipes() {
  ctx.fillStyle = '#0f0';
  pipes.forEach(p => {
    // top pipe
    ctx.fillRect(p.x, p.top.y, pipeWidth, p.top.height);
    // bottom pipe
    ctx.fillRect(p.x, p.bottom.y, pipeWidth, p.bottom.height);
  });
}

function updatePipes() {
  pipes.forEach(p => p.x -= 2);
  // remove off-screen pipes
  if (pipes.length && pipes[0].x + pipeWidth < 0) {
    pipes.shift();
  }
  // add new pipe
  if (frameCount % 100 === 0) {
    createPipe();
  }
}

function checkCollision() {
  for (let p of pipes) {
    // bird rect
    const bx1 = bird.x;
    const bx2 = bird.x + bird.width;
    const by1 = bird.y;
    const by2 = bird.y + bird.height;
    // top pipe rect
    const tx1 = p.x;
    const tx2 = p.x + pipeWidth;
    const ty1 = p.top.y;
    const ty2 = p.top.y + p.top.height;
    // bottom pipe rect
    const bx = p.x;
    const bxw = pipeWidth;
    const byb = p.bottom.y;
    const byh = p.bottom.height;

    // collision with top pipe
    if (bx1 < tx2 && bx2 > tx1 && by1 < ty2 && by2 > ty1) {
      return true;
    }
    // collision with bottom pipe
    if (bx1 < bx + bxw && bx2 > bx && by1 < byb + byh && by2 > byb) {
      return true;
    }
    // score when passing
    if (!p.passed && p.x + pipeWidth < bird.x) {
      p.passed = true;
      score++;
    }
  }
  return false;
}

function drawScore() {
  ctx.fillStyle = '#000';
  ctx.font = '20px Arial';
  ctx.fillText('Score: ' + score, 10, 25);
}

function loop() {
  if (gameOver) {
    ctx.fillStyle = 'rgba(0,0,0,0.5)';
    ctx.fillRect(0,0,canvas.width,canvas.height);
    ctx.fillStyle = '#fff';
    ctx.font = '30px Arial';
    ctx.fillText('Game Over', canvas.width/2 - 80, canvas.height/2);
    ctx.font = '20px Arial';
    ctx.fillText('Press Space to Restart', canvas.width/2 - 110, canvas.height/2 + 30);
    return;
  }
  ctx.clearRect(0,0,canvas.width,canvas.height);
  bird.update();
  bird.draw();
  updatePipes();
  drawPipes();
  drawScore();
  if (checkCollision()) {
    gameOver = true;
  }
  frameCount++;
  requestAnimationFrame(loop);
}

function resetGame() {
  bird.y = canvas.height/2;
  bird.velocity = 0;
  pipes.length = 0;
  frameCount = 0;
  score = 0;
  gameOver = false;
  loop();
}

document.addEventListener('keydown', (e) => {
  if (e.code === 'Space') {
    if (gameOver) {
      resetGame();
    } else {
      bird.up();
    }
  }
});

// start the game
loop();
