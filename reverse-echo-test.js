// 临时验证脚本：19900 端口? 不，监听 19800，收到连接即应答 reverse-ok 后关闭
require('net').createServer(s => {
  console.log('client-connected');
  s.write('reverse-ok\n');
  s.end();
}).listen(19800, () => console.log('pc-listening-19800'));
