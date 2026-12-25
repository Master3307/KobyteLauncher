docker build -t kobytelauncher/processtranslations .
IMAGE_ID=`docker create -t kobytelauncher/processtranslations .`

docker cp ${IMAGE_ID}:/processTranslations/out ./out
